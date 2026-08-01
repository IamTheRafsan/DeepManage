# Multi-Tenancy — Operator & Developer Manual

DeepManage now hosts many independent businesses on one backend and one
database. This document is how you run it and how you use it.

Everything below was executed against MySQL 8.0.46 with Flyway at V6 and
`ddl-auto=validate`. Where a status code or response body is quoted, it is the
one the server actually returned.

---

## 1. The model in one page

Three tables sit above the business data:

| Table | Holds | Key |
|---|---|---|
| `tenant` | one row per business | `tenant_id` (UUID) |
| `account` | one row per **person**, platform-wide — email + password hash | `account_id` (UUID) |
| `membership` | which person may enter which business, and with which roles | `(account_id, tenant_id)` |

Every business table (`product`, `sale`, `role`, `user`, …) carries a
`tenant_id` column. Hibernate's `@TenantId` on `BaseEntity` appends
`WHERE tenant_id = ?` to every read and fills the column on every write. No
service or repository code passes a tenant around.

**A person and a user are different things.** `account` is the login identity.
`user` is a tenant-local employee record used for audit attribution
(`created_by_id`) and role assignment. One `account` can map to a `user` row in
each business it belongs to.

**One person belongs to one business.** The `membership` table can physically
hold several rows per account, and the isolation machinery would cope, but
nothing in the product creates them: registration makes one, `/user/add` makes
one, and there is no endpoint that adds a second. Login assumes it and the
client has no picker. If you hand-insert a second membership you get the
warning described in §4, not a second business to choose from.

Two token types, both HS256 JWTs:

| Token | Lifetime | Carries | Accepted by |
|---|---|---|---|
| `ACCESS` | 1h | `accountId`, `tenantId`, `userId` | every business endpoint |
| `REFRESH` | 30d | `accountId` only | nothing yet — see §8 |

The tenant is pinned into the token at sign-in and never changes for that
token's life. This is what lets every downstream layer trust the `tenantId`
claim without rechecking it.

---

## 2. Deploying

Set these. The first one is not optional in production:

```bash
export DEEPMANAGE_JWT_SECRET="$(openssl rand -base64 48)"   # min 32 bytes
export SPRING_DATASOURCE_URL="jdbc:mysql://<host>:3306/deep_manage"
export SPRING_DATASOURCE_USERNAME=...
export SPRING_DATASOURCE_PASSWORD=...
export SPRING_JPA_DDL_AUTO=validate      # the default; do not use `update`
```

The app refuses to start if the secret is blank or is the key that was once
hardcoded in source — that key is in git history and must be treated as public.
Anyone holding it can mint a token for any `tenantId` and read any business's
books.

Optional overrides: `DEEPMANAGE_JWT_ACCESS_VALIDITY` (`1h`),
`DEEPMANAGE_JWT_REFRESH_VALIDITY` (`30d`).

Flyway runs on boot and is the only thing permitted to change the schema.
`ddl-auto=update` must stay off: it never drops an index nor alters a column
type, so it silently leaves pre-tenancy unique indexes in place — which is
exactly how a business ends up unable to create a warehouse because another
business already used that name.

Verify a deployment took:

```
Successfully validated 6 migrations
Current version of schema `deep_manage`: 6
Started DeepManageApplication
```

If validation fails, the schema and the entities disagree — fix it with a new
migration, never by relaxing `ddl-auto`.

---

## 3. Creating a business

```bash
curl -X POST https://api.example.com/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"email":"owner@shop.com","password":"password123",
       "displayName":"Jane Owner","businessName":"Jane's Hardware"}'
```

`201 Created`:

```json
{"status":"AUTHENTICATED","accessToken":"eyJ...","refreshToken":"eyJ..."}
```

Password must be 8–100 characters. A duplicate email returns `401` with
`"Registration could not be completed. Try a different email address."` —
deliberately vague, so the endpoint cannot be used to enumerate who has an
account here. A validation failure returns `400` naming the field.

One call provisions the whole business, all under the new `tenant_id`:

- a `tenant` (status `TRIAL`) and an `account`, joined by an `ACTIVE` membership
- an **Owner** role holding all 77 permissions
- the owner's tenant-local `user` row
- `ShopSettings`, a **Main Warehouse**, a **Main Outlet**, and a **Cash**
  payment type — without the last two a new business cannot record a sale

The returned token is already scoped to the new business. The client can start
using it immediately; there is no separate sign-in step.

> The register response returns only `{status, accessToken, refreshToken}` —
> unlike login, it omits `tenant` and `user`. Clients that need the tenant id
> decode the `tenantId` claim from the token (the Flutter app already does).

---

## 4. Signing in

```bash
curl -X POST .../auth/login -H 'Content-Type: application/json' \
  -d '{"email":"owner@shop.com","password":"password123"}'
```

There is one response shape. Sign-in always lands in the account's business:

```json
{"status":"AUTHENTICATED","accessToken":"eyJ...","refreshToken":"eyJ...",
 "tenant":{"tenantId":"...","name":"Jane's Hardware","slug":"janes-hardware",
           "status":"TRIAL","roles":["Owner"],"selectable":true},
 "user":{...}}
```

Wrong password and unknown email both return `401 "Email or password is
incorrect."` An account whose membership is unusable — revoked, or the business
suspended — gets a distinct message: `"This account has no active business. Ask
an owner to restore your access."` That is the message a deleted staff member
sees, so support can act on it rather than chasing a password problem.

If legacy data leaves an account with more than one usable membership, login
does not fail and does not ask: it signs in to the **earliest** one and writes a
`WARN` naming the account and the count. Treat that line as data to clean up.

---

## 5. Working inside a business

Attach the access token to everything:

```bash
curl .../product/view -H "Authorization: Bearer $ACCESS_TOKEN"
```

Scoping is automatic and total. Two businesses can hold the same category
names, product codes and barcodes without colliding. An id belonging to another
business returns `404`, not `403` — the API never confirms that someone else's
record exists.

Permissions come from the roles on the **membership**, not from the `user` row —
the same table the filter re-reads on every request, which is why a role change
or a revocation lands immediately. A membership with no roles can sign in but
gets `403` on every endpoint, read and write alike; `/user/add` refuses to
create one (§7).

Missing or malformed token → `403`. Wrong token *type* for the endpoint → `401`.

---

## 6. Changing which business a person is in

There is no switcher: one account, one business, so there is nothing to switch
between. `/auth/select-tenant`, `/auth/switch-tenant` and `/auth/my-businesses`
were removed along with the Flutter screens that called them.

To move someone, revoke the old membership and insert a new one (§7), then have
them sign in again. Membership is re-read from the database on every request, so
the revocation takes effect on their next call — not when their token expires.

If the product ever needs one person in several businesses, the storage already
supports it: add rows to `membership`, restore a selection response from
`LoginService`, and give the client a picker. Nothing in the isolation layer has
to change.

---

## 7. Administering businesses and people

Staff are managed from the app (below). The platform-level operations — the ones
that act on a business as a whole — have no UI and no endpoint; they are direct
SQL.

**Suspend a business** (blocks sign-in; data retained):

```sql
UPDATE tenant SET status = 'SUSPENDED' WHERE tenant_id = '...';
```

`TenantStatus`: `TRIAL` and `ACTIVE` permit access; `SUSPENDED` and `CLOSED` do
not. Existing access tokens keep working until they expire (≤1h) — the filter
checks membership usability, which checks tenant status, so the next request
after the update is already rejected.

**Revoke a person's access** — prefer `DELETE /user/delete/{id}`, which does
exactly this. In SQL:

```sql
UPDATE membership SET status = 'REVOKED', updated_at = NOW(6)
 WHERE account_id = '...' AND tenant_id = '...';
```

`MembershipStatus`: `ACTIVE`, `INVITED`, `REVOKED`. Only `ACTIVE` can sign in —
`INVITED` is reserved for an invite flow that does not exist yet (§8).

**Disable a person everywhere:**

```sql
UPDATE account SET status = 'DISABLED' WHERE account_id = '...';
```

### Adding a staff member

`POST /user/add`, with the owner's token, is the whole flow. One call writes all
three rows — the tenant-local `user`, the platform-wide `account`, and the
`ACTIVE` membership joining them with the roles from the request. The new person
signs in at `/auth/login` with the email and password you supplied.

```bash
curl -X POST .../user/add -H "Authorization: Bearer $OWNER_TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"firstName":"Sam","lastName":"Staff","email":"sam@shop.com",
       "password":"Password123","gender":"MALE","mobile":"01700000000",
       "city":"Dhaka","address":"...","role_id":["<id from /role/view>"]}'
```

Two things this endpoint is fussier about than `/auth/register`: the role field
is `role_id` (a set of ids, at least one — see below), and the password must
carry an uppercase, a lowercase and a digit. `gender` is the enum spelling,
`MALE`/`FEMALE`, not `Male`.

**The business comes from the caller's token, never from the email.** An address
that reads like `employee1@janes-hardware.com` is cosmetic; what places the
person is the `tenantId` claim of whoever made the call. Emails remain unique
platform-wide, so an address already used by another business is refused with
`400 "Email already exists: ..."` rather than dying on the unique index as a
500.

At least one role is required, and the server now enforces it: `role_id` carries
`@NotEmpty`, so an omitted or empty set returns `400 "At least one role is
required"`. It used to carry `@NotNull`, which could never fire — the field is
initialised to an empty set — so a request without roles created someone who
signed in successfully and then got `403` on every endpoint, read and write
alike. That reads to the user as a broken app, not a misconfigured account.

The rest of the lifecycle keeps `account` in step, because login reads `account`
and nothing else:

| Call | Effect on the login identity |
|---|---|
| `PUT /user/update/{id}` with a new `email` | moves the login to the new address (rejected if taken) |
| `PUT /user/update/{id}` with a new `password` | re-hashes `account.password_hash` |
| `PUT /user/change-password` | checks and replaces `account.password_hash` |
| `DELETE /user/delete/{id}` | sets membership `REVOKED` — sign-in stops immediately |

`change-password` carries no id: it always acts on whoever holds the token, and
its body needs all three of `currentPassword`, `newPassword`, `confirmPassword`.
To reset someone else's password an owner uses `/user/update/{id}`.

Deletion revokes rather than removing the row, so `created_by_id` on old sales
and purchases still resolves to a name. An owner cannot delete their own user
(`400 "You cannot delete your own user."`); that would leave the business with
no way in. A deleted person signing in gets `401 "This account has no active
business…"`, and any token they still hold stops working on its next request —
`JwtAuthFilter` re-reads the membership every time, so revocation does not wait
for the hour to run out.

---

## 8. Known gaps

**No refresh endpoint.** Every sign-in issues a 30-day `REFRESH` token, and
nothing can redeem it. Access tokens expire after an hour and the Flutter client
treats any `401` as a hard logout, so people are signed out hourly. Either add
`POST /auth/refresh`, or stop issuing a token that does nothing.

**No self-service invite.** An owner can create staff, but only by choosing
their password and telling it to them out of band. There is no invite email and
no first-login password reset, so the owner knows every employee's credentials.

Lesser notes: entity JSON responses include `tenantId`; the owner's `user` row
gets only a first name at registration, so audit columns render as `"Jane null"`
until the owner edits their profile; the id generators (`CustomUserID`,
`CustomRoleID`) read `MAX+1` without a lock, so two users created in the same
business at the same instant can collide — the loser gets a rejected insert,
never a cross-tenant write.

---

## 9. Client notes (Flutter)

- One Dio interceptor in `lib/Service/AppSetup.dart` attaches the stored token.
  It fills in `Authorization` only when the caller has not set one, so a header
  passed deliberately is never replaced by whatever prefs happen to hold.
- `tenantId` is persisted by decoding the token's `tenantId` claim, not from the
  response body — so it is populated identically after register and login.
- `AuthGate` routes on bloc state: `AuthSuccess` → app, everything else →
  `LoginScreen`. On sign-in it pops to root, resets the nav to Home and
  regenerates the content key, so a different person signing in on the same
  device cannot see the previous session's cached lists.
- `AuthRepository.login()` clears stored session data *before* calling the
  server, so a failed sign-in cannot leave the device looking authenticated.
- `401` triggers logout, never a silent retry.
- The app has no signup screen; `/auth/register` is API-only today. Staff are
  created from the in-app user screens, which call `/user/add`.

---

## 10. Regression tests worth keeping green

`./mvnw test` — 26 tests. Every one of these suites exists because the
corresponding bug shipped once already:

| Suite | Guards |
|---|---|
| `TenantIsolationTest` | reads and writes stay inside one tenant |
| `RegistrationTenantBindingTest` | signup rows carry the real tenant, not the `__unscoped__` sentinel — Hibernate resolves the tenant at *session open*, so `@Transactional` on the registration entry point silently misfiles an entire business |
| `UnscopedAccessTest` | a query with no tenant bound returns **nothing**, rather than every business's rows |
| `AccessTokenWithoutUserRowTest` | a membership with no `user_id` can still be issued a token |
| `StaffProvisioningTest` | staff created by `/user/add` can actually sign in, land in the *creator's* business, lose access when deleted, and keep their login working across email and password changes |

`StaffProvisioningTest` asserts across the create→authenticate seam
deliberately. Each of the four bugs it covers passed its own layer's checks:
`/user/add` returned `201`, the update returned `200`, the delete returned
`200`. They were only visible by then trying to log in.

Note that the test suite runs on H2 with Flyway disabled and
`ddl-auto=create-drop`. It cannot catch schema drift, missed indexes, or
`NOT NULL` violations. **A green suite is not evidence that a deployment will
boot** — validate against a MySQL copy before shipping.
