"use strict";

const WEEK = 7 * 24 * 60 * 60 * 1000;
const LIVE = 5 * 60 * 1000;

function startExpiry(now, localTrialEndsAt) {
  if (!Number.isSafeInteger(now) || !Number.isSafeInteger(localTrialEndsAt) || localTrialEndsAt <= now)
    throw new Error("Trial not active");
  return Math.min(localTrialEndsAt, now + WEEK);
}

function trialStatus(uid, saved, now) {
  const expiry = saved?.uid === uid && Number.isSafeInteger(saved.expiresAt) ? saved.expiresAt : 0;
  const eligible = expiry > now && expiry <= now + WEEK;
  return {uid, source:"trial", state:"TRIAL", eligible, used:expiry > 0, verifiedAt:now,
    offlineExpiresAt:eligible ? expiry : 0, expiresAt:eligible ? Math.min(expiry, now + LIVE) : 0};
}

module.exports = {WEEK,LIVE,startExpiry,trialStatus};
