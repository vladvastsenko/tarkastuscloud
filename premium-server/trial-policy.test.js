"use strict";
const t = require("node:test");
const a = require("node:assert/strict");
const {WEEK,LIVE,startExpiry,trialStatus} = require("./trial-policy");
const now = 1760000000000;
t("trial is bounded by the local remainder and by seven server days", () => {
  a.equal(startExpiry(now, now+WEEK+1), now+WEEK);
  a.equal(startExpiry(now, now+1000), now+1000);
  a.throws(() => startExpiry(now, now));
  a.throws(() => startExpiry(now, "1760000100000"));
});
t("the status action grants only the trial owner and stops at the deadline", () => {
  const record={uid:"a", expiresAt:now+WEEK};
  const positive=trialStatus("a",record,now);
  a.equal(positive.source,"trial");
  a.equal(positive.verifiedAt,now);
  a.equal(positive.expiresAt,now+LIVE);
  a.equal(positive.offlineExpiresAt,now+WEEK);
  a.equal(trialStatus("a",record,now+WEEK).eligible,false);
  a.equal(trialStatus("b",record,now).eligible,false);
  a.equal(trialStatus("a",null,now).eligible,false);
});
