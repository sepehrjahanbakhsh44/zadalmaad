// One-time administrator bootstrap. Run only from a trusted machine with
// Firebase Admin credentials; never ship this script or credentials in either APK.
const admin = require("firebase-admin");

if (!process.env.FIREBASE_PROJECT_ID || !process.env.ADMIN_UID) {
  throw new Error("Set FIREBASE_PROJECT_ID and ADMIN_UID.");
}
admin.initializeApp({ projectId: process.env.FIREBASE_PROJECT_ID });
admin.auth().setCustomUserClaims(process.env.ADMIN_UID, { admin: true })
  .then(() => {
    console.log("Administrator claim assigned.");
    return admin.app().delete();
  })
  .catch((error) => {
    console.error(error);
    process.exitCode = 1;
  });
