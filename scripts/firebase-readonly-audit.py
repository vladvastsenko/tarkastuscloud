"""Report only selected configuration facts, never raw API responses or user records."""
import json
import os
import urllib.request
import urllib.error
import urllib.parse
from pathlib import Path

PROJECT = "tarkastus-cloud"
NUMBER = "425303240003"
PACKAGE = "fi.vladi.tarkastuscloud"
TOKEN = os.environ["AUDIT_ACCESS_TOKEN"]
assert TOKEN
BASE = f"https://firebase.googleapis.com/v1beta1/projects/{PROJECT}"
EXPECTED = {"SHA_1": "ecd6ce941543e92ea89938ef13f2185a9395eaaf",
            "SHA_256": "5ae050fda66bdd28efbd178c811fceb3aeb3669c0f8a0b6ae8e279c6a87612d7"}

def read(label, url):
    try:
        req = urllib.request.Request(url, headers={"Authorization": "Bearer " + TOKEN}, method="GET")
        with urllib.request.urlopen(req, timeout=15) as result:
            return json.load(result)
    except urllib.error.HTTPError as error:
        print(f"{label}: unavailable (HTTP {error.code})")
    except (OSError, ValueError):
        print(f"{label}: unavailable (network or format error)")
    return None

def listing(label, url, key):
    result = []
    for _ in range(50):
        page = read(label, url)
        if page is None:
            return None
        result.extend(page.get(key, []))
        token = page.get("nextPageToken")
        if not token:
            return result
        url = url.split("?")[0] + "?" + urllib.parse.urlencode({"pageToken": token})
    print(f"{label}: incomplete (pagination limit)")
    return None

apps = listing("Android apps", BASE + "/androidApps", "apps")
if apps is not None:
    cloud = next((a for a in apps if a.get("packageName") == PACKAGE), None)
    if cloud:
        app_id = urllib.parse.quote(cloud["appId"], safe="")
        certs = read("SHA certificates", BASE + "/androidApps/" + app_id + "/sha")
        if certs is not None:
            for kind, expected in EXPECTED.items():
                found = any(c.get("certType") == kind and c.get("shaHash", "").replace(":", "").lower() == expected
                            for c in certs.get("certificates", []))
                print(f"Permanent signing {kind} registered: {found}")
        config = read("Play Integrity config", f"https://firebaseappcheck.googleapis.com/v1beta/projects/{NUMBER}/apps/{app_id}/playIntegrityConfig")
        if config is not None:
            print("Play Integrity configuration exists: True")
    else:
        print("Cloud Android registration missing")

auth = read("Authentication config", f"https://identitytoolkit.googleapis.com/admin/v2/projects/{PROJECT}/config")
if auth is not None:
    signin = auth.get("signIn", {})
    email = signin.get("email", {})
    print("Email/password sign-in enabled:", email.get("enabled", False) and email.get("passwordRequired", False))
    print("Anonymous Firebase sign-in enabled:", signin.get("anonymous", {}).get("enabled", False))
    print("Client sign-up disabled:", auth.get("client", {}).get("permissions", {}).get("disabledUserSignup", False))
    print("Identity Platform subtype:", auth.get("subtype", "unspecified"))
    print("Auth blocking trigger count:", len(auth.get("blockingFunctions", {}).get("triggers", {})))
google = listing("Google sign-in config", f"https://identitytoolkit.googleapis.com/admin/v2/projects/{PROJECT}/defaultSupportedIdpConfigs", "defaultSupportedIdpConfigs")
if google is not None:
    print("Google sign-in enabled:", any(p.get("name", "").endswith("/google.com") and p.get("enabled", False) for p in google))

services = listing("App Check enforcement", f"https://firebaseappcheck.googleapis.com/v1beta/projects/{NUMBER}/services", "services")
if services is not None:
    for service in services:
        name = service.get("name", "").split("/")[-1]
        if name in {"firestore.googleapis.com", "identitytoolkit.googleapis.com", "firebaseauth.googleapis.com", "firebasestorage.googleapis.com", "firebasedatabase.googleapis.com"}:
            print(f"App Check {name}: {service.get('enforcementMode', 'unspecified')}")

databases = read("Firestore databases", f"https://firestore.googleapis.com/v1/projects/{PROJECT}/databases")
if databases is not None:
    default = next((d for d in databases.get("databases", []) if d.get("name", "").endswith("/(default)")), None)
    print("Default Firestore database exists:", default is not None)
    if default:
        print("Firestore location:", default.get("locationId", "unknown"))
        print("Firestore type:", default.get("type", "unknown"))

release = read("Firestore rules release", f"https://firebaserules.googleapis.com/v1/projects/{PROJECT}/releases/cloud.firestore")
if release is not None:
    name = release.get("rulesetName", "")
    if name.startswith(f"projects/{PROJECT}/rulesets/"):
        rules = read("Deployed ruleset", "https://firebaserules.googleapis.com/v1/" + name)
        if rules is not None:
            files = rules.get("source", {}).get("files", [])
            current = Path("firestore.rules").read_text(encoding="utf-8").strip()
            print("Deployed Firestore rules exactly match repository:", len(files) == 1 and files[0].get("content", "").strip() == current)
    else:
        print("Firestore ruleset not verified: unexpected resource name")

expected = ["verifyPremium", "preparePremiumRegistration", "completePremiumEmailRegistration",
            "signInExistingGoogle", "completePremiumGoogleRegistration", "blockDirectRegistration", "cleanupDeletedAccount"]
observed = {}
complete = True
for version in ["v1", "v2"]:
    funcs = listing(f"Cloud Functions {version}", f"https://cloudfunctions.googleapis.com/{version}/projects/{PROJECT}/locations/europe-west1/functions", "functions")
    if funcs is None:
        complete = False
        continue
    for func in funcs:
        name = func.get("name", "").split("/")[-1]
        if name in expected:
            observed[name] = func.get("state", func.get("status", "unknown"))
for name in expected:
    print(f"Function {name}: {observed.get(name, 'not found in europe-west1' if complete else 'not verified')}")
print("Metadata audit complete; no account or report records queried; no configuration changed.")
