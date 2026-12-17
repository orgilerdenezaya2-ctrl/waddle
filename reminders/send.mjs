// Waddle reminder sender. Runs every 30 minutes from GitHub Actions.
// - Repeatable projects: a reminder at each slot from 1 PM to 9 PM, repeated every
//   30 minutes while a slot is missed, with a stronger message after 2 misses in a row.
// - 9:30 PM to 1 AM: every 30 minutes, lists the projects not finished today.
import admin from 'firebase-admin';

const sa = JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT || 'null');
if (!sa) { console.log('FIREBASE_SERVICE_ACCOUNT secret is missing. Nothing sent.'); process.exit(0); }
admin.initializeApp({ credential: admin.credential.cert(sa) });
const db = admin.firestore();
const APP_URL = process.env.APP_URL || '';
const TEST = process.env.TEST === 'true';
const RESET = process.env.RESET === 'true';

const pad = n => String(n).padStart(2, '0');
const addD = (s, n) => { const [y, m, d] = s.split('-').map(Number); const t = new Date(Date.UTC(y, m - 1, d + n)); return `${t.getUTCFullYear()}-${pad(t.getUTCMonth() + 1)}-${pad(t.getUTCDate())}`; };
const wd = s => { const [y, m, d] = s.split('-').map(Number); return (new Date(Date.UTC(y, m - 1, d)).getUTCDay() + 6) % 7; };
const wkStart = s => addD(s, -wd(s));

// Local date (the day ends at 1 AM) and minutes since midnight (00:xx counts as 24:xx).
function localNow(tz) {
  const parts = t => Object.fromEntries(new Intl.DateTimeFormat('en-CA', { timeZone: tz, year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', hourCycle: 'h23' }).formatToParts(t).map(p => [p.type, p.value]));
  const now = parts(new Date());
  const shifted = parts(new Date(Date.now() - 3600e3));
  const h = +now.hour, m = +now.minute;
  return { date: `${shifted.year}-${shifted.month}-${shifted.day}`, min: h * 60 + m + (h < 1 ? 1440 : 0) };
}
const SLOT_A = 13 * 60, SLOT_B = 21 * 60;
const slots = n => [...Array(n)].map((_, i) => Math.round(SLOT_A + (n > 1 ? i * (SLOT_B - SLOT_A) / (n - 1) : 0)));
const list = a => a.length < 2 ? a.join('') : a.slice(0, -1).join(', ') + ' and ' + a[a.length - 1];

async function forUser(uref) {
  const u = (await uref.get()).data() || {};
  if (!TEST && !RESET && u.nativeApp && Date.now() - u.nativeApp < 3 * 864e5) { console.log('Android app handles reminders for this user.'); return; }
  const tz = u.tz || 'Asia/Ulaanbaatar';
  const { date: td, min } = localNow(tz);
  if (RESET) {
    const ps = await uref.collection('docs').orderBy(admin.firestore.FieldPath.documentId()).startAt('p-').endAt('p-\uf8ff').get();
    for (const d of ps.docs) {
      const p = d.data(); if (!p || !p.start || !p.deadline) continue;
      const len = Math.max(0, Math.round((Date.parse(p.deadline) - Date.parse(p.start)) / 864e5));
      await d.ref.update({ start: td, deadline: addD(td, len) });
      console.log(`Reset ${p.name}: ${td} to ${addD(td, len)}`);
    }
    return;
  }
  const tokSnap = await uref.collection('tokens').get();
  const tokens = tokSnap.docs.map(d => d.id);
  console.log(`User has ${tokens.length} device(s). Local time ${td} ${Math.floor(min / 60) % 24}:${pad(min % 60)}`);
  if (!tokens.length) return;

  let title = '', body = '';
  if (TEST) { title = 'Waddle'; body = 'Test reminder. Pip says hi!'; }
  else {
    const docs = uref.collection('docs');
    const FP = admin.firestore.FieldPath.documentId();
    const [pSnap, daySnap, planSnap] = await Promise.all([
      docs.orderBy(FP).startAt('p-').endAt('p-').get(),
      docs.where('date', '==', td).get(),
      docs.doc('w-' + wkStart(td)).get()
    ]);
    const plan = planSnap.exists ? planSnap.data() : null;
    const done = {};
    for (const d of daySnap.docs) {
      const v = d.data();
      if (d.id.startsWith('s-')) done[v.pid] = (done[v.pid] || 0) + (+v.minutes || 0);
      if (d.id.startsWith('c-') && v.counts) for (const [pid, n] of Object.entries(v.counts)) done[pid] = (done[pid] || 0) + (+n || 0);
    }
    const active = pSnap.docs.map(d => d.data()).filter(p => p && p.start <= td && p.deadline >= td).filter(p => {
      const pp = plan?.projects?.[p.id];
      const rest = pp?.restDays ?? p.restDays ?? [];
      p._t = pp?.targetMin ?? (p.kind === 'repeat' ? p.times : p.targetMin);
      p._c = done[p.id] || 0;
      return !rest.includes(wd(td));
    });
    const unfinished = active.filter(p => p._c < p._t);
    if (min >= 21 * 60 + 30 && min <= 25 * 60) {
      if (unfinished.length) {
        title = 'Did you do the thing?';
        body = `${list(unfinished.map(p => p.name))} ${unfinished.length > 1 ? 'aren’t' : 'isn’t'} done yet today.`;
      }
    } else if (min >= SLOT_A) {
      const msgs = [];
      for (const p of unfinished.filter(p => p.kind === 'repeat')) {
        const due = slots(p._t).filter(x => x <= min).length, missed = due - p._c;
        if (missed >= 2) msgs.push(`You missed ${p.name} ${missed === 2 ? 'twice' : missed + ' times'} in a row (${p._c} of ${p._t}).`);
        else if (missed === 1) msgs.push(`Time for ${p.name}! ${p._c} of ${p._t} done.`);
      }
      if (msgs.length) { title = 'Pip’s reminder'; body = msgs.join(' '); }
    }
  }
  if (!title) return;
  const block = `${td}#${Math.floor(min / 30)}`;
  if (!TEST && u.lastBlock === block) { console.log('Already sent in this half hour.'); return; }
  await uref.set({ lastBlock: block, lastSentAt: Date.now() }, { merge: true });
  const res = await admin.messaging().sendEachForMulticast({
    tokens,
    data: { title, body },
    webpush: {
      notification: { title, body, icon: APP_URL + 'icon-192.png', badge: APP_URL + 'icon-192.png', tag: 'waddle', renotify: true },
      fcmOptions: APP_URL ? { link: APP_URL } : undefined
    }
  });
  await Promise.all(res.responses.map((r, i) => {
    const code = r.error?.code || '';
    if (code) console.log(`Device ${i + 1} failed: ${code} ${r.error.message || ''}`);
    if (/registration-token-not-registered|invalid-registration-token/.test(code)) return uref.collection('tokens').doc(tokens[i]).delete();
  }));
  console.log(`Sent to ${res.successCount}/${tokens.length} devices: ${body}`);
}

const users = await db.collection('users').listDocuments();
for (const u of users) { try { await forUser(u); } catch (e) { console.error('User failed:', e.message); } }
console.log('Done.');
