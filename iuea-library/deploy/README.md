# Hosting

[usomi.nzabb.tech](https://usomi.nzabb.tech) runs these three containers: the site (nginx), the API (Spring Boot) and Postgres. Apache on the server handles https and forwards to port 8885, which only the server itself can reach.

## Put a new version live

```bash
cd /opt/usomi && git pull --ff-only
cd iuea-library/deploy && docker compose up -d --build --wait
```

Database changes run by themselves when the API starts.

## First time

Clone the repository to `/opt/usomi`, then create `iuea-library/deploy/.env`, readable by root only:

```bash
DB_PASSWORD=      # openssl rand -hex 24
JWT_SECRET=       # openssl rand -hex 32
```

Everything else is optional, and goes in the same file. Without `GMAIL_USER` and `GMAIL_APP_PASSWORD` nobody can confirm a new account or reset a password. The rest are listed in [the server's README](../backend/README.md).

## Back up

```bash
docker compose exec -T db pg_dump -U usomi usomi | gzip > usomi-$(date +%F).sql.gz
```
