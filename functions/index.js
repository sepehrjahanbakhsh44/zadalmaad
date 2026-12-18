const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { onDocumentCreated, onDocumentUpdated } = require("firebase-functions/v2/firestore");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");

initializeApp();
const db = getFirestore();
const TOPIC = "zadalmaad-announcements";

function requireAdmin(request) {
  if (!request.auth || request.auth.token.admin !== true) {
    throw new HttpsError("permission-denied", "Administrator access is required.");
  }
}

function cleanText(value, field, maxLength, required = false) {
  if (typeof value !== "string") {
    if (required) throw new HttpsError("invalid-argument", field + " is required.");
    return "";
  }
  const result = value.trim();
  if (required && !result) throw new HttpsError("invalid-argument", field + " is required.");
  if (result.length > maxLength) throw new HttpsError("invalid-argument", field + " is too long.");
  return result;
}

exports.publishAnnouncement = onCall({ enforceAppCheck: false }, async (request) => {
  requireAdmin(request);
  const title = cleanText(request.data?.title, "Title", 100, true);
  const body = cleanText(request.data?.body, "Body", 5000, true);
  const imageUrl = cleanText(request.data?.imageUrl, "Image URL", 2048);
  const doc = await db.collection("announcements").add({
    title,
    body,
    imageUrl: imageUrl || null,
    published: true,
    createdAt: FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp(),
    createdBy: request.auth.uid
  });
  return { id: doc.id };
});

exports.updateAnnouncement = onCall({ enforceAppCheck: false }, async (request) => {
  requireAdmin(request);
  const id = cleanText(request.data?.id, "Announcement ID", 128, true);
  const title = cleanText(request.data?.title, "Title", 100, true);
  const body = cleanText(request.data?.body, "Body", 5000, true);
  const imageUrl = cleanText(request.data?.imageUrl, "Image URL", 2048);
  const ref = db.collection("announcements").doc(id);
  const snapshot = await ref.get();
  if (!snapshot.exists) throw new HttpsError("not-found", "Announcement not found.");
  await ref.update({ title, body, imageUrl: imageUrl || null, updatedAt: FieldValue.serverTimestamp() });
  return { id };
});

exports.deleteAnnouncement = onCall({ enforceAppCheck: false }, async (request) => {
  requireAdmin(request);
  const id = cleanText(request.data?.id, "Announcement ID", 128, true);
  await db.collection("announcements").doc(id).delete();
  return { id };
});

// Send a push only when a new announcement is first published.
exports.notifyAnnouncementCreated = onDocumentCreated("announcements/{announcementId}", async (event) => {
  const data = event.data?.data();
  if (!data || data.published !== true) return;
  const message = {
    topic: TOPIC,
    notification: {
      title: data.title || "اعلان جدید زادالمعاد",
      body: (data.body || "").slice(0, 180)
    },
    data: {
      announcementId: event.params.announcementId,
      type: "announcement"
    },
    android: {
      priority: "high",
      notification: {
        channelId: "zadalmaad_announcements",
        sound: "default"
      }
    }
  };
  if (data.imageUrl) message.notification.imageUrl = data.imageUrl;
  await getMessaging().send(message);
});
