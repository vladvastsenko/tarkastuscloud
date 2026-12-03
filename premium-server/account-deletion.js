"use strict";
/** Remove account identifiers and registration permits. Retain only the hashed
 * purchase document ID and deletion time to prevent reusing an existing purchase.
 * Repeated Auth deletion events are harmless. Never erase user-owned Drive files.
 */
async function eraseAccountRegistration(db, uid, now = Date.now()) {
  if (typeof uid !== "string" || !uid) throw new Error("Missing deleted account UID");
  const claims = db.collection("premiumRegistrationClaims");
  const permits = db.collection("premiumRegistrationPermits");
  for (const collection of [claims, permits]) {
    // Limit each read; no unbounded write batch. Each transaction rechecks ownership.
    while (true) {
      const result = await collection.where("uid", "==", uid).limit(100).get();
      if (result.empty) break;
      for (const doc of result.docs) {
        await db.runTransaction(async tx => {
          const snap = await tx.get(doc.ref);
          if (!snap.exists || snap.data().uid !== uid) return;
          if (collection === claims) {
            const permitHash = snap.data().permitHash;
            const related = typeof permitHash === "string" && /^[a-f0-9]{64}$/.test(permitHash)
              ? permits.doc(permitHash) : null;
            const permit = related ? await tx.get(related) : null;
            if (permit?.exists && permit.data().claimId === doc.id) tx.delete(related);
            // set without merge: remove UID, email/session hashes and permit link.
            tx.set(doc.ref, {deletedAt: now});
          } else tx.delete(doc.ref);
        });
      }
    }
  }
}
module.exports = {eraseAccountRegistration};
