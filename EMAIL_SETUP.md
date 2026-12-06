# Email setup (SMTP2GO)

JobTracker emails users their reminders (follow-ups, interviews, deadlines). It sends them through **SMTP2GO** by default. AWS SES still works if you prefer it (see the end).

## 1. Set up SMTP2GO

1. Sign up at smtp2go.com. The free plan sends 1,000 emails a month.
2. **Verify a sender** (Sending → Verified Senders):
   - **Sender domain (recommended):** add the DNS records SMTP2GO shows you (SPF, DKIM and a tracking CNAME) at your domain registrar. Mail from any address on that domain is then accepted and is far less likely to land in spam.
   - **Single sender email:** quicker, but avoid free addresses such as Gmail as the sender; receiving servers often treat them as spoofed.
3. **Create an SMTP user** (Sending → SMTP Users → Add SMTP User). Note the username and password; it's not your SMTP2GO login.

## 2. Configure the backend

Set these environment variables wherever the backend runs:

| Variable | Value |
| --- | --- |
| `EMAIL_FROM` | The verified sender, e.g. `noreply@yourdomain.com` |
| `EMAIL_FROM_NAME` | Optional display name (default `JobTracker`) |
| `SMTP2GO_USERNAME` | The SMTP user's username |
| `SMTP2GO_PASSWORD` | The SMTP user's password. Keep it secret: never commit it. |
| `SMTP2GO_PORT` | Optional. Default `2525`, which works on hosts that block the usual mail ports (Render, many cloud providers). `587` and `8025` also work. |

`EMAIL_PROVIDER` defaults to `smtp2go`, so you don't need to set it.

The app starts without these settings, but every email then fails with a clear message in the logs.

## 3. Send a test email

Sign in, then call the test endpoint with your access token. It sends only to your own account's address:

```bash
curl -X POST http://localhost:8080/test/send-test-email -H "Authorization: Bearer <access token>"
```

- `200`: sent. Check your inbox, and SMTP2GO's **Reports → Activity**.
- `502`: SMTP2GO refused the email; the message says why. Common causes:
  - `535 Authentication failed`: wrong SMTP username or password.
  - "sender not verified": `EMAIL_FROM` isn't a verified sender or on a verified domain.
  - A connection timeout: the host blocks the port; try `SMTP2GO_PORT=2525` or `8025`.

## When sending fails

A reminder whose email fails is retried after 1, 5, 15 and 60 minutes. After 5 failed attempts the app stops trying, logs the error, and keeps the reminder in the app. The last error is stored on the notification (`lastEmailError`). This stops a lasting problem, such as a wrong password, from using up SMTP2GO's monthly quota.

## Using AWS SES instead

Set `EMAIL_PROVIDER=ses`, `EMAIL_FROM` (a verified SES identity), `AWS_REGION`, and AWS credentials with `ses:SendEmail`. `AWS_SES_FROM_EMAIL` is still read if `EMAIL_FROM` isn't set.
