# Billetterie

A webapp to manage the ticketing for a non-profit [Devoxx4KidsQC](https://www.devoxx4kids.org/quebec/) event

## AI/code agents

See `AGENTS.md` for guidelines on using AI/code assistants with this project.

## See it in action

https://billetterie.devoxx4kids.montreal-jug.org

or

https://billetterie.devoxx4kids.montrealjug.org

because, well, we can't decide which domain to use 🤷

## Features

- **Parents (bookers)**: register their children to the workshops of the event, with a personal link received
  by email (no password); the home page presents the event (French / English tabs) and its morning and afternoon workshops.
- **Admins**: manage the events and workshops, check the children in, search them, print the lists, email the
  parents (all the participants, the waiting list, or one parent), ask the parents of the children who came for
  their feedback, edit the email templates, follow the bookers
  (check-ins, no-shows, blacklist), manage the volunteers (invitations, meals, workshops, expense receipts) and
  look at the data (charts by year or event).
- **Volunteers**: answer for each event and choose their meal with their personal link; with an account (created
  from an emailed invitation), they sign in to the event of the day, comment on the children or report an issue to
  the admins, give their feedback, and send their expense receipts (emailed to the team, never stored).

See [RELEASE_NOTES.md](./RELEASE_NOTES.md) for the details of the latest features.

## Accounts and roles

Everyone signs in on `/admin/login`:

| Role      | Account                                                    | Lands on                                                    |
|-----------|------------------------------------------------------------|-------------------------------------------------------------|
| admin     | `ADMIN_USER` / `ADMIN_PASSWORD` (see *Configure security*) | `/admin/events`                                             |
| volunteer | their email address and the password they chose from the admin's invitation (« ✉ Invite », Volunteers page), or a username and password set by an admin | `/admin/volunteer-space` (the event of the day, expenses; no admin actions) |

The parents never sign in: their personal link (a signature of their email address) is their access.

With the `local` profile, the admin is `admin` / `password`.

## Run the app in development

Make sure to have a Docker daemon running (so that tests and dev. can start the postgresql and mailhog containers).

And then:

`./mvnw spring-boot:run`

On Windows (PowerShell), quote the Maven properties, or PowerShell splits them:

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=local"
```

### Using development profiles

To ease local development, two profiles are available:
- `local`: for day to day development
- `local-mail`: to test sent emails locally (it's a group that loads `local` and `mailhog` profiles in the expected order) (see [email module documentation](./src/main/java/org/montrealjug/billetterie/email/README.md#how-to-test-locally) for more)

You can set your desired profile on the command line:

```shell
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
``` 
or 
```shell
./mvnw spring-boot:run -Dspring-boot.run.profiles=local-mail
```
This can also be done in your `IDE` configuration.

### Tailwind build integration

We use `tailwind` for our `css`.  

***Tailwind build is disabled for now, to speed dev.***

***To enable it:***
- ***remove the `skip` tag in the `frontend-maven-plugin` in the `pom.xml`***
- ***replace the tags in the `admin_layout.jte` and `guest_layout.jte` by the commented one***


The generation of the `main.css` file is handled by the `frontend-maven-plugin` during the build.

The admin pages load the Tailwind browser build from jsDelivr, pinned to an exact version with its
[Subresource Integrity](https://developer.mozilla.org/en-US/docs/Web/Security/Subresource_Integrity) hash
(`admin_layout.jte`). To upgrade it, change the version and its `integrity`, for instance:

```shell
curl -s https://cdn.jsdelivr.net/npm/@tailwindcss/browser@<version>/dist/index.global.js | openssl dgst -sha384 -binary | openssl base64 -A
```

As explained [in the documentation of the plugin](https://github.com/eirslett/frontend-maven-plugin/blob/master/README.md#what-is-this-plugin-not-meant-to-do), it is focused on the build process, not on the `dev` experience. Especially, it is not possible to use it to launch tasks in `watch` mode (maven will simply stop the process).
To run `tailwind` in `watch` mode during dev, you have to use a dedicated `shell` and launch, from the project root directory:
```shell
npm --prefix src/main/tailwind run watch
```

Coupled with `spring-boot-dev-tools`, and our `local` profile this will update generated `css` on any changes in the templates, making the changes visible in the browser on refresh. 

### Issues you could encounter

#### Spotless format

If you have a failure during compilation, make sure to run:

```shell
./mvnw spotless:apply
```

to make sure your files are formatted according to our convention.

#### Java version

Builds target Java 25 (see `java.version` in the `pom.xml`); `.sdkmanrc` pins the matching JDK if you use SDKMAN!. Java 25 is also required by the AOT cache used in the container image.

#### Database schema changes

If the database schema changed, because of JPA entities, the safest way to rebuild everything is... to delete your DB!

Simply issue this command:

```shell
docker-compose down
# or  docker-compose --profile mailhog down
```

Hibernate (`ddl-auto: update`) adds the new tables and columns, but never relaxes a constraint: a local database
created when the email of the volunteers was required needs:

```sql
ALTER TABLE volunteer ALTER COLUMN email DROP NOT NULL, ALTER COLUMN email_signature DROP NOT NULL;
```

## Run the app in production (fly.io)

### Dumping the database and injecting it in docker backed local postgresql

```shell
fly proxy 5432 -a billetterie-db
pg_dump postgres://username:password@localhost:5432/billetterie  > ./billetterie.sql
dropdb -U myuser  -h localhost -p 25432 mydatabase
createdb -U myuser  -h localhost -p 25432 mydatabase
psql -U myuser -d mydatabase -h localhost -p 25432  -f billetterie.sql
```

### Database schema changes

Notes for administrators connecting to the Fly.io db: you can't simply destroy it. 

Here are commands that could help:

```shell
# open a postgres shell
fly postgres connect -a billetterie-db
# list databases
\l
# drop the database altogether
DROP DATABASE billetterie;
# if that fails because of existing connections, list them and kill them
select pid,state from pg_stat_activity;
select pg_terminate_backend(`PID`);
# re create the DB
CREATE DATABASE billetterie;
# Make sure user billetterie can interact with its database
GRANT ALL PRIVILEGES ON DATABASE "billetterie" to billetterie;
```

### Configure the SMTP Server in production

Set those environment variables:

* MAIL_SERVER , defaults to in-v3.mailjet.com
* MAIL_USER
* MAIL_PASSWORD

### Configure a non default RSA Key

The RSA key is used to create signatures of the email addresses of the booker; this signature is then used to identify and manage the bookings of the user (booker).

```bash
# Generate a 2048-bit RSA private key in PKCS#8 format
openssl genpkey -algorithm RSA -out private_key.pem -pkeyopt rsa_keygen_bits:2048
```

then set the env. variable / secret `APP_RSA_KEY`

### Configure the address of the site

`APP_BASE_URL` is the public address of the site: `https://billetterie.devoxx4kids.montrealjug.org`, set in
`fly.toml` (`[env]`); the emails' links all use it. Without it, the links are built from the request's `Host`
header, which the sender of the request chooses: someone could ask for the personal link of a parent and point it
to their own site (Host header injection). The app refuses to start if the value is not an `http(s)` address.
Locally, leave it empty: the links follow the address you use.

### Configure security

Set at least those environment variables:
* `ACTUATOR_PASSWORD`, defaults to `actuator` 😱😉
* `ADMIN_PASSWORD`, defaults to `password` 😱😉

You can also set:
* `ADMIN_USER`, defaults to `admin` to... set the `admin` username
* `ADMIN_SESSION_COOKIE_NAME`, defaults to `BILLETTERIE_SESSION` to ... set the `admin` session cookie name

Use long random values for the passwords (a password manager's generator, 20+ characters): the admin account
can do everything.

### What protects the admins' and volunteers' sessions

Following the [OWASP ASVS](https://owasp.org/www-project-application-security-verification-standard/) and the
OWASP cheat sheets (see `SecurityConfiguration`):

* **Session cookie**: `HttpOnly`, `Secure`, `SameSite=Strict`, limited to `/admin`, never in the URL; a new
  session id on sign in (session fixation); cleared on logout, which is a `POST`.
* **CSRF**: every change under `/admin` carries the synchronizer token of the session (a hidden field of the
  forms, an `X-CSRF-TOKEN` header of the scripts' requests, both added by `layouts/csrf_script.jte`); the sign in
  form too. The public pages are authorized by the signed personal links, not by a cookie.
* **Brute force**: 5 failed sign ins for a username from one client (its IP, from the `Fly-Client-IP` header of
  the proxy) lock this username for this client for 15 minutes; 50 from any clients lock it for everyone. So
  guessing stops, but nobody can lock the admins out from their own computer. Usernames are locked whether they
  exist or not (a lock tells nothing about the accounts); the error never says which of the username or password
  is wrong.
* **Volunteers' passwords**: BCrypt hashes; 8 characters minimum, 72 bytes maximum (what BCrypt reads), not a
  common password, not containing the username. Changing the password or the username of a volunteer, or deleting
  them, ends their open sessions.
* **Invitations**: a random token (256 bits), single use, valid 7 days; only its SHA-256 is stored.
* **Expense receipts**: required, JPEG, PNG, WebP or PDF recognized by their first bytes (never by their name),
  10 MB at most, 20 per day and per volunteer. **No receipt is stored**, photo or PDF: it is emailed, attached, to
  `EXPENSES_EMAIL` (default `quebec@devoxx4kids.org`), synchronously, so a failed email saves nothing and the
  volunteer is asked to try again. The photos are resized and re-encoded in the browser before sending (no GPS
  metadata).
* **Editable emails**: the admins write the whole text of each email (`EmailBody`): the variables, the lists,
  the buttons and the separators are the only markup, everything else is HTML-escaped, and a button only links
  to an `http`/`https` address.
* **Parents' feedback**: the form is opened with the parent's signed personal link, like their bookings page,
  and refused to a parent whose children did not come (checked in); one answer per parent and event, the comment
  (2000 characters at most) is always escaped.
* **Bulk emails**: the promotion of the active event only goes to confirmed addresses, never to the blacklist.
  A *Delay sending* checkbox spaces the emails out (`app.mail.throttle-per-minute`, `MAIL_THROTTLE_PER_MINUTE`,
  50 per minute by default); the queue is in memory (lost if the app restarts) and a daily cap of the provider
  is not enforced.
* **Every endpoint**: `EndpointSecurityTest` reads all the routes from Spring MVC and checks that each one under
  `/admin` needs a signed in user and the CSRF token for a change, that a volunteer only reaches their space, and
  that the public routes are exactly the reviewed ones: a new public route fails the test until it is reviewed.
* **Headers**: `Content-Security-Policy` (no plugins, no framing by other sites, forms and scripts' requests to
  this site only), `Strict-Transport-Security`, `X-Frame-Options: SAMEORIGIN`, `X-Content-Type-Options`,
  `Referrer-Policy: same-origin` (the personal links never leak to other sites), `Permissions-Policy`.

The integration tests sign in like a browser does, with the CSRF token: see `TestSessions`.
