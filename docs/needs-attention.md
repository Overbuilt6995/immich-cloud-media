# Needs attention

## Where each item gets done

- **N1** ⏸ Joash opens the upstream pull request.
- **N2** ⏸ sign in on the phone and test against the real server.

### N1 — ⏸ 🔵 blocked — open the upstream pull request

2026-12-31: `feat/custom-headers` is pushed to the fork. The agent's GitHub token may not open pull requests on upstream, so Joash opens it.

### N2 — ⏸ 🟡 blocked — not tested against the real server

2026-12-31: tested on an emulator with a fake HTTPS server only. Unproven: Cloudflare Access with a real token, the gallery fork's API, and browsing in the photo picker on Android 17. Release build (`33e77d2`) installed on the Pixel the same day. The name and value boxes (`00b1054`) are newer than that build and are not on the phone yet. Needs an Access service token and an API key, which Joash enters in the app.
