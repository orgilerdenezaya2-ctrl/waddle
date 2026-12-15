# Waddle

Project accountability app with Pip the penguin. Installable on your phone (PWA), with sign-in, sync and push reminders.

- `index.html`: the app (the same page as the Claude-hosted website). Run `./build.sh` to copy it into `app/`.
- `app/`: what GitHub Pages serves. `firebase-config.js` holds the public Firebase web config.
- `reminders/send.mjs`: runs every 30 minutes on GitHub Actions and sends push reminders.
- `firestore.rules`: database rules (each person can only read and write their own data).

## One-time setup

1. **Firebase project**: at https://console.firebase.google.com, add a project (Analytics can be off). The free Spark plan is enough.
2. **Web app**: Project settings → General → Your apps → Web `</>` → register "Waddle" → copy the `firebaseConfig` values into `app/firebase-config.js`.
3. **Sign-in**: Build → Authentication → Get started → Email/Password → Enable. Then Authentication → Settings → Authorized domains → add `<your-github-name>.github.io`.
4. **Database**: Build → Firestore Database → Create database → production mode → Rules tab → paste `firestore.rules` → Publish.
5. **Push key**: Project settings → Cloud Messaging → Web Push certificates → Generate key pair → put the key in `vapidKey` in `app/firebase-config.js`.
6. **Reminder sender**: Project settings → Service accounts → Generate new private key. In this GitHub repo: Settings → Secrets and variables → Actions → New repository secret named `FIREBASE_SERVICE_ACCOUNT`, with the whole JSON file as its value. Never commit this file.
7. **Hosting**: Settings → Pages → Source: GitHub Actions. The app is at `https://<your-github-name>.github.io/waddle/`.

To send a test notification: Actions → Reminders → Run workflow.

GitHub's scheduled runs can start a few minutes late, and they pause if the repo has no activity for 60 days (re-enable them in the Actions tab).
