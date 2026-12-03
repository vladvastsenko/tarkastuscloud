const test = require("node:test");
const assert = require("node:assert/strict");
const {eraseAccountRegistration} = require("./account-deletion");
test("deletion scrubs only the deleted account, blocks purchase reuse, and is idempotent", async () => {
  const hash = "a".repeat(64);
  const stores = {
    premiumRegistrationClaims: new Map([["purchase",{uid:"deleted",emailHash:"private",sessionHash:"private",permitHash:hash}],["other",{uid:"other"}]]),
    premiumRegistrationPermits: new Map([[hash,{uid:"deleted",claimId:"purchase"}],["orphan",{uid:"deleted"}],["other",{uid:"other"}]])
  };
  const db = {collection(name) {
    const store = stores[name];
    const c = {doc(id) { return {id,store}; }, where(key,op,uid) { return {limit(n) { return {async get() {
      const docs = [...store].filter(([,v])=>v[key]===uid).slice(0,n).map(([id])=>({id,ref:c.doc(id)}));
      return {docs,empty:docs.length===0};
    }}; }}; }};
    return c;
  }, async runTransaction(fn) { await fn({
    async get(ref) { return {exists:ref.store.has(ref.id),data:()=>ref.store.get(ref.id)}; },
    set(ref,data) {ref.store.set(ref.id,data);}, delete(ref) {ref.store.delete(ref.id);}
  }); }};
  await eraseAccountRegistration(db,"deleted",123);
  await eraseAccountRegistration(db,"deleted",456);
  assert.deepEqual(stores.premiumRegistrationClaims.get("purchase"),{deletedAt:123});
  assert.deepEqual(stores.premiumRegistrationClaims.get("other"),{uid:"other"});
  assert.deepEqual([...stores.premiumRegistrationPermits.keys()],["other"]);
});
