<div align="center">

<img src="docs/sn0rt-logo.png" alt="sn0rt logo" width="200"/>

# sn0rt

### *The World's Best URL Snortener™* 🐷

**Why have long URLs when you can have short ones?**
We snort 'em down to size! Because nobody has time for 47-character URLs when 8 will do.

[![Built with Quarkus](https://img.shields.io/badge/Built%20with-Quarkus-4695EB?style=for-the-badge&logo=quarkus)](https://quarkus.io/)
[![Java 21](https://img.shields.io/badge/Java-21-orange?style=for-the-badge&logo=openjdk)](https://openjdk.org/)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-17-336791?style=for-the-badge&logo=postgresql)](https://www.postgresql.org/)

</div>

---

## ✨ Features (aka Snort Powers)

| Feature | Description |
|---------|-------------|
| ⚡ **Snort Speed** | Faster than a pig finding truffles. URL snorting in milliseconds! |
| 🎯 **Custom Snorts** | Name your links whatever you want. Go wild! Be creative! Snort responsibly. |
| 📊 **Snort Analytics** | See how many times your link got snorted. Yes, we count every single snort. |
| 📱 **QR Snorts** | Auto-magical QR codes! Point, scan, snort. It's that easy. |
| 🔒 **Secure Snorting** | Your URLs are safe with us. We take our snorting very seriously. |
| 🎨 **Pretty Snorts** | Because if you're gonna snort URLs, they better look fabulous doing it. |

## 🚀 Quick Start (Get Snorting!)

### What You'll Need

- **JDK 21** - Because we're fancy like that
- **PostgreSQL** - For storing all your glorious snorts (or use Docker Compose)
- **Maven** - The wrapper is included, you're welcome

### Fire It Up! 🔥

Start the application with live reload (snort reloading?):

```bash
./mvnw quarkus:dev
```

**Boom!** 💥 Your snortener is now running at:
- 🏠 **Homepage**: http://localhost:8080 - The fabulous landing page
- 👑 **Your Links**: http://localhost:8080/admin - Where the magic happens (log in as `alice`/`alice-oink-oink`)
- 🛠️ **Dev UI**: http://localhost:8080/q/dev/ - For the curious minds
- 📚 **API Docs**: http://localhost:8080/q/swagger-ui - Because documentation matters

In dev mode a local Keycloak starts by itself. `alice` is an admin, `bob` and `carol` are ordinary users; passwords are `<name>-oink-oink`.

### 🔑 Login (Keycloak, and Only Keycloak)

Everyone logs in through Keycloak; sn0rt stores no passwords. The realm, including the login pages, is in `keycloak/` and is imported when Keycloak starts for the first time. Later changes to the realm file don't reach an existing realm.

### 👥 Users (No Spammers in the Pigsty)

1. New people choose **Request access** on the login page and say what they need sn0rt for.
2. They wait until an admin accepts them under **Users** (`/admin/users`).
3. Accepted users see and manage only their own links. Admins see all links.

Blocking a user also stops all of their short URLs. To turn off new requests, set `REGISTRATION_ENABLED=false` before the first start, or switch off *User registration* in Keycloak later.

### 👑 The First Admin

On the first start, Keycloak creates the user `ADMIN_USERNAME` with the one-time password `ADMIN_PASSWORD`. It asks for a new password at the first login. To make someone else an admin, give them the realm role `admin` in Keycloak.

## 🐳 Docker Deployment (Containerized Snorting)

### Build Your Snort Container

```bash
./mvnw package
docker build -f src/main/docker/Dockerfile.jvm -t sn0rt:latest .
```

### Run with Docker Compose

```bash
cp .env.example .env   # then fill in the passwords
docker compose up -d
```

sn0rt runs on http://localhost:8080 and Keycloak's admin console on http://localhost:8181.

### Deploy with Coolify

`compose.coolify.yml` runs sn0rt and its Keycloak on one domain, with the login pages under `/auth`.

1. Create two PostgreSQL databases: one with user and database `sn0rt`, one with user and database `keycloak`.
2. Create an application from this repository with the build pack *Docker Compose* and the file `/compose.coolify.yml`. Turn on *Preserve repository during deployment*.
3. Set `PUBLIC_URL`, `ADMIN_EMAIL`, `DB_HOST`, `DB_PASSWORD`, `KEYCLOAK_DB_HOST` and `KEYCLOAK_DB_PASSWORD`. The hosts are the databases' UUIDs.
4. Give the `caddy` service your domain and deploy.
5. Log in as `admin` with the generated `SERVICE_PASSWORD_SN0RTADMIN`.

Keycloak's admin console is not public. Reach it through SSH, then open http://localhost:8181/auth/admin:

```bash
ssh -L 8181:localhost:8181 your-server
```

### 📦 GitHub Container Registry

We've got CI/CD! Every push to `main` automatically builds and publishes a fresh Docker image:

```bash
docker pull ghcr.io/d135-1r43/sn0rt:snapshot
```

## 🔨 Building and Testing

### Run Tests (Make Sure Nothing's Broken)

```bash
./mvnw test
```

All tests follow the **Given-When-Then** pattern. We're civilized here. 🎩

### Build Package

```bash
./mvnw package
```

### Build Uber-JAR (The Chonky Boi)

```bash
./mvnw package -Dquarkus.package.jar.type=uber-jar
java -jar target/*-runner.jar
```

## ⚡ Native Executable (For Speed Demons)

Want blazing-fast startup and tiny memory footprint? Go native!

```bash
./mvnw package -Dnative
```

No GraalVM? No problem! Build in a container:

```bash
./mvnw package -Dnative -Dquarkus.native.container-build=true
```

Run your lightning-fast native snortener:

```bash
./target/sn0rt-1.0.0-SNAPSHOT-runner
```

> **Note**: Native builds can take a while. Perfect time for a coffee break ☕

## 🎯 API Usage (For the Programmers)

### Create a Short URL

**Option 1: The Clicky Way** 🖱️
Just go to http://localhost:8080/admin and use the fancy web form.

**Option 2: The Cool Way** 😎

The API needs an access token of an accepted user. Get one by approving a code in your browser (install `jq` first):

```bash
REALM=https://your-domain.com/auth/realms/sn0rt   # the dev Keycloak's address is in the Dev UI
LOGIN=$(curl -s -d client_id=sn0rt-cli $REALM/protocol/openid-connect/auth/device)
echo "$LOGIN" | jq -r .verification_uri_complete   # open this and approve
TOKEN=$(curl -s -d client_id=sn0rt-cli -d grant_type=urn:ietf:params:oauth:grant-type:device_code \
  -d device_code=$(echo "$LOGIN" | jq -r .device_code) $REALM/protocol/openid-connect/token | jq -r .access_token)
```

The token is valid for 15 minutes.

```bash
# Let us pick a random code for you
curl -H "Authorization: Bearer $TOKEN" -X POST http://localhost:8080/shorten \
  -H "Content-Type: application/json" \
  -d '{"url": "https://example.com/very/long/url"}'

# Be fancy with a custom code
curl -H "Authorization: Bearer $TOKEN" -X POST http://localhost:8080/shorten \
  -H "Content-Type: application/json" \
  -d '{"url": "https://example.com/very/long/url", "customCode": "my-awesome-link"}'
```

### Use Your Snorted URL

```bash
curl -L http://localhost:8080/{shortCode}
```

It redirects! Like magic! ✨

### Get Stats

```bash
curl -H "Authorization: Bearer $TOKEN" http://localhost:8080/stats/{shortCode}
```

### Download QR Code PDF

```bash
curl -H "Authorization: Bearer $TOKEN" http://localhost:8080/admin/qr/{shortCode}/pdf -o qr-code.pdf
```

Perfect for printing and sticking on everything! 📄

## 🛠️ Tech Stack (The Good Stuff)

Built with love and these awesome technologies:

| Technology | What It Does |
|------------|--------------|
| [Quarkus 3.28.4](https://quarkus.io/) | The supersonic, subatomic Java framework |
| Java 21 | Because we like our Java fresh and modern |
| PostgreSQL | Where all the snorts are stored |
| Hibernate ORM Panache | Makes database stuff not painful |
| Qute | Templating that doesn't make you cry |
| [Quarkus QR Code](https://docs.quarkiverse.io/quarkus-barcode/dev/index.html) | For those fancy scannable squares |
| [Quarkus PDFBox](https://docs.quarkiverse.io/quarkus-pdfbox/dev/index.html) | PDF generation without the headache |
| Keycloak + Quarkus OIDC | Keeps the bad guys out |
| GitHub Actions | Automatic builds because manual is for chumps |

## 🤝 Contributing

Found a bug? Want to add a feature? Have a hilarious idea for the copy?

**Contributions are welcome!** Please feel free to submit a Pull Request. Just remember:
- Keep it snorty 🐷
- Follow the Given-When-Then test pattern
- Make it fabulous ✨

## 📝 License

This project uses the Quarkus framework under the Apache License 2.0.

---

<div align="center">

**Made with 💖 and 🐷 snorts**

[⭐ Star us on GitHub](https://github.com/d135-1r43/sn0rt) • [🐛 Report Bug](https://github.com/d135-1r43/sn0rt/issues) • [✨ Request Feature](https://github.com/d135-1r43/sn0rt/issues)

</div>
