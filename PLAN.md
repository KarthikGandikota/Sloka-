# Sloka — Application Plan

A scheduled gathering app for devotional lectures, speeches, and talks. People sign in, browse sessions, join a Google Meet call during the booked time, or set a reminder if the session has not started yet.

This document is the source of truth for product, architecture, hosting, cost, security, and build order. We implement against this plan.

---

## 1. What we are building

**Sloka** is the lobby, schedule, and reminder layer. **Google Meet** is the actual call.

Sloka does not rebuild video calling. Meet already handles audio, video, mute, screen share, and joining from phone or laptop. Sloka owns:

- Identity (who you are)
- Roles (host vs listener)
- Session catalog (name, speaker, time)
- Time-gated join
- Reminders when a session is not live yet

```text
Listener / Creator
        |
        v
   Sloka Android app
   - login
   - session list
   - join window
   - notify me
        |
        +-- Firebase Auth / Firestore / FCM
        |
        +-- Cloud Functions (OTP, Meet link, reminders)
        |
        v
   Google Meet app / browser
   (the live lecture)
```

### Current repo state

Phase 0 foundation is in place:

| Item | Value |
| --- | --- |
| App name | Sloka |
| Package | `com.example.sloka` |
| UI | Jetpack Compose + Material 3, saffron theme, navigation shell |
| Min SDK | 31 |
| Target / compile SDK | 36 |
| Backend | Firebase project `sloka-840b2` wired (Auth + Firestore) |
| Auth | Placeholder screens only |
| Theme | Saffron `#FF7A1A`, warm background, dynamic color off |
| Icon | Golden Sunrise Book logo |

---

## 2. Product decisions (locked for v1)

These close the gaps in the original idea so the first build stays consistent.

| Topic | Decision | Why |
| --- | --- | --- |
| Platform | Android first | Repo is already an Android app |
| Call provider | Google Meet, opened from Sloka | Fastest reliable path; no custom WebRTC |
| Meet inside Sloka UI | No embedded video in v1 | Meet Embed is web-oriented; opening the Meet app is stable on Android |
| Login identity | User chooses **Email** or **Mobile** | Matches the requested flow |
| Login proof | **OTP** as the primary sign-in | Safer than passwords for a community app; you asked about OTP hosting |
| Password | Optional later, not required in v1 | Email + password was the first idea; OTP covers both email and phone with one flow |
| Role | Chosen after first login: **Creator** or **Listener** | Stored on the profile; switchable later from Settings |
| Who can host | Only Creator accounts | Listeners join and set reminders |
| Dual use | A Creator can also join other sessions as a listener | Real people both speak and listen |
| Session name | Required; shown to every user | Requested |
| Time slot | Start + end, stored in UTC, shown in device local time | Avoids timezone bugs |
| Join rule | Join button active from **5 minutes before start** until **end** | Gives people time to settle in |
| Early / late | Before window: **Notify me**. After end: session moves to Past | Requested |
| Meet link visibility | Hidden until the join window | Stops link sharing and early drop-in |
| Reminders | Push notification at start (and 10 minutes before, optional) | Requested |
| Color | Saffron `#FF7A1A` as primary brand color | Requested; kesari saffron, not gold-yellow |
| Language | English UI in v1; copy ready for later Hindi/regional strings | Keep v1 shippable |

### Role behavior

**Listener**

1. Signs in
2. Sees upcoming and live sessions
3. Taps a session
4. If live (or in the 5-minute early window): **Join call**
5. If upcoming: **Notify me**
6. At start time, phone notifies; user opens Sloka and joins Meet

**Creator**

1. Signs in and chooses Creator
2. Connects a Google account once (needed to mint a Meet link)
3. Creates a session: name, short description, date, start, end
4. Sloka creates a unique Meet link and stores it privately
5. At start time, Creator taps **Start / Join** and hosts in Meet
6. Creator can cancel or edit a session before it starts

---

## 3. Google Meet integration

**Yes. Sloka can use Google Meet as the call engine.**

### What “integrate Meet” means in v1

1. Creator creates a session in Sloka.
2. Backend creates a Google Meet meeting owned by that creator’s Google account.
3. Sloka stores `meetingUri` (example: `https://meet.google.com/abc-mnop-xyz`).
4. During the join window, **Join call** opens that URI with an Android intent.
5. If the Meet app is installed, it opens there. Otherwise the browser opens Meet.

```kotlin
val intent = Intent(Intent.ACTION_VIEW, Uri.parse(meetingUri))
context.startActivity(intent)
```

Users stay in Meet for the lecture. When they leave Meet, they return to Sloka.

### How the Meet link is created

There are two Google APIs. We use the one that works for normal Gmail creators.

| Method | Works for personal Gmail | Works for Workspace | v1 choice |
| --- | --- | --- | --- |
| Google Calendar API, event with `conferenceData` (`hangoutsMeet`) | Yes | Yes | **Primary** |
| Google Meet REST API `spaces.create` | Often blocked / Workspace-oriented | Yes | Later, only if we standardize on Workspace |
| Creator pastes a Meet link by hand | Yes | Yes | **Fallback** if Google connect fails |

Calendar flow on the backend:

1. Creator grants Calendar access (`calendar.events`).
2. Cloud Function creates a Calendar event for the session slot with `conferenceDataVersion=1` and `conferenceSolutionKey.type = hangoutsMeet`.
3. Function reads `hangoutLink` / Meet entry point.
4. Function stores the Meet URI in a private Firestore document.
5. Calendar event can stay (creator sees it on their calendar) or be deleted after the link is copied. Keeping it is useful for the host.

Each session gets its **own** Meet conference. Links are never reused across sessions.

### Meet limits we must design around

These limits come from the **host Google account**, not from Sloka.

| Host account | People | Group call length (3+ people) |
| --- | --- | --- |
| Free personal Gmail | 100 | **60 minutes** |
| Google One / Workspace paid plans | 100–1000 depending on plan | Up to 24 hours |

Devotional talks often run longer than 60 minutes. v1 rules:

- Default session length: **45–60 minutes**
- Creator UI warns if duration exceeds 60 minutes and the connected Google account is a free personal account
- For longer satsangs, the host needs a paid Google plan that allows longer group meetings
- Soft cap in Sloka: 100 expected listeners, matching free Meet

### Meet hosting rules inside the product

- Creator should join a few minutes early and admit people if Meet knocking is on
- Recommend Meet access: **Trusted** or host-admitted for community sessions
- Sloka never puts the Meet URL on the public session card
- Join is allowed only for signed-in users, and only inside the time window
- After the session ends, the stored link is treated as expired for join purposes

### What we will not do in v1

- Custom in-app video
- Recording pipeline
- Live chat inside Sloka (Meet chat is enough)
- YouTube live simulcast

Those can come after the core loop works.

---

## 4. User journeys

### 4.1 First launch

```text
Splash
  -> Login method: Email | Mobile
      -> Email: enter email -> send OTP -> enter 6-digit code
      -> Mobile: enter phone -> send SMS OTP -> enter 6-digit code
  -> If new user: name + role (Creator | Listener)
  -> If Creator: optional Connect Google (required before first session create)
  -> Home
```

### 4.2 Returning user

```text
Splash -> Firebase session still valid -> Home
```

If the session expired, return to Login.

### 4.3 Listener joins a live session

```text
Home (Live now)
  -> Session detail
  -> Join call
  -> App checks: signed in, session live, link exists
  -> Opens Google Meet
```

### 4.4 Listener sets a reminder

```text
Home (Upcoming)
  -> Session detail
  -> Notify me
  -> Save reminder
  -> Schedule local alarm + server FCM job
  -> At T-10 min and T-0: notification
  -> Tap notification -> Session detail -> Join call
```

### 4.5 Creator hosts

```text
Creator home
  -> Create session
  -> Name, description, date, start, end
  -> Backend mints Meet link
  -> Session appears in Upcoming for everyone
  -> At start: Creator opens session -> Start call -> Meet
```

---

## 5. Screens

| Screen | Who | Purpose |
| --- | --- | --- |
| Splash | All | Brand + session check |
| Login method | Signed out | Email or Mobile |
| OTP verify | Signed out | 6-digit code, resend timer |
| Complete profile | New user | Display name + role |
| Home | All | Live now, Upcoming, Past |
| Session detail | All | Name, host, time, Join or Notify |
| Create session | Creator | Form + duration warning |
| My sessions | Creator | Edit / cancel upcoming |
| Connect Google | Creator | OAuth for Meet creation |
| Notifications inbox | All | Reminder history |
| Profile / Settings | All | Role switch, logout, Google disconnect |
| Empty / error / offline | All | Clear recovery actions |

### Home layout

- Top: Sloka wordmark, saffron header
- Tabs or sections: **Live now**, **Upcoming**, **Past**
- Card: session name, creator name, local start–end, status chip (`Live`, `Starts in 2h`, `Ended`)
- Primary action on card: **Join** or **Notify me**

### Session detail

- Large session name
- Host name
- Date and time in the user’s timezone
- Description
- Status
- One primary button:
  - `Join call` when inside the window
  - `Notify me` / `Reminder set` when upcoming
  - `Session ended` when past

---

## 6. Visual design

Primary brand color: **Saffron `#FF7A1A`**

`#FF7A1A` is kesari saffron. `#F4C430` reads as gold-yellow and is not used. White text on saffron is weak, so use deep brown/ink text on saffron surfaces.

| Token | Hex | Use |
| --- | --- | --- |
| Saffron | `#FF7A1A` | Primary buttons, header, live chip |
| Saffron dark | `#E05E00` | Pressed state, icons on light bg |
| Cream | `#FFF4EB` | App background |
| Ink | `#2B2118` | Primary text |
| Muted ink | `#6B5E4E` | Secondary text |
| White | `#FFFFFF` | Cards |
| Live green | `#2E7D32` | Live status |
| Danger | `#B3261E` | Errors, cancel |

Theme rules:

- Turn **off** Material You dynamic color so the phone wallpaper cannot replace saffron
- Light theme first; dark theme later
- Large tap targets; readable type for older devotees
- Session name is the most prominent text on every card

---

## 7. Architecture

### 7.1 Recommended stack

| Layer | Choice | Cost to start |
| --- | --- | --- |
| Android app | Kotlin, Jetpack Compose, Navigation, ViewModel | Free |
| Auth | Firebase Authentication + custom OTP backend | Free for email; SMS is paid |
| Database | Cloud Firestore | Free tier, then pay as you go |
| Server logic | Firebase Cloud Functions (Node.js) | Needs Blaze plan; generous free monthly quota |
| Push | Firebase Cloud Messaging | Free |
| Email OTP delivery | Brevo (300 emails/day free) or Resend (100/day free) | Free for MVP |
| SMS OTP delivery | Firebase Phone Auth **or** MSG91 | Paid per SMS |
| Meet links | Google Calendar API via creator OAuth | Free Google Cloud quota for this volume |
| Crash / analytics | Firebase Crashlytics + Analytics | Free |
| Abuse protection | Firebase App Check | Free |
| Local reminders | WorkManager + exact alarms | Free, on device |

### 7.2 Why a backend exists

The Android app must never:

- Generate or check OTPs by itself
- Hold email/SMS provider secrets
- Hold Google OAuth client secrets
- Decide alone that a Meet link may be revealed

Cloud Functions do those jobs.

### 7.3 High-level components

```text
+------------------+       +------------------------+
| Sloka Android    | <---> | Firebase Auth          |
| Compose UI       |       | Firestore              |
| FCM receiver     |       | FCM                    |
| WorkManager      |       | App Check              |
+--------+---------+       +-----------+------------+
         |                             |
         | HTTPS callable              | triggers
         v                             v
+------------------+       +------------------------+
| Cloud Functions  | ----> | Brevo / MSG91 / Gmail  |
| requestOtp       |       | Calendar API           |
| verifyOtp        |       +------------------------+
| createSession    |
| joinSession      |
| scheduleReminder |
+------------------+
```

### 7.4 Android package plan

```text
com.example.sloka
  MainActivity
  SlokaApp
  ui/
    theme/          saffron Color.kt, Theme.kt
    navigation/
    auth/
    home/
    session/
    creator/
    profile/
  data/
    auth/
    session/
    reminder/
    user/
  domain/
    model/
    usecase/
  notify/
    ReminderWorker
    SlokaFirebaseMessagingService
```

Keep UI, domain, and data separate so Meet, OTP, and Firestore can change without rewriting screens.

---

## 8. Data model (Firestore)

All timestamps stored as UTC `Timestamp`. The app formats them in the device timezone.

### `users/{uid}`

```text
uid
displayName
role: "creator" | "listener"
email: string | null
phone: string | null
googleConnected: boolean
createdAt
updatedAt
fcmTokens: string[]
```

### `sessions/{sessionId}`  (safe for signed-in list reads)

```text
sessionId
title
description
creatorId
creatorName
startsAt
endsAt
joinOpensAt          // startsAt minus 5 minutes
status: "scheduled" | "live" | "ended" | "cancelled"
createdAt
updatedAt
```

Public session documents **do not** contain the Meet URL.

### `sessions/{sessionId}/private/meet`  (locked)

```text
meetingUri
meetingCode
calendarEventId
hostGoogleEmail
createdAt
```

Readable only by:

- the creator, always
- a signed-in user, through `joinSession`, and only inside the join window

Firestore rules alone are a second lock. The callable function is the main gate.

### `reminders/{uid_sessionId}`

```text
uid
sessionId
notifyAt             // startsAt, and optionally startsAt minus 10 minutes
status: "scheduled" | "sent" | "cancelled"
createdAt
```

### `otpChallenges/{challengeId}`  (server only)

```text
channel: "email" | "sms"
destinationHash
codeHash
expiresAt            // 5 minutes
attemptCount
consumed: boolean
createdAt
```

Never store raw OTP codes. Never let the client read this collection.

### `rateLimits/{key}`

Used by Functions to throttle OTP sends per email, phone, IP, and device.

---

## 9. Authentication design

### 9.1 Login UX

One screen, two tabs:

- **Email**
- **Mobile**

Email path:

1. User enters email
2. App calls `requestEmailOtp`
3. User enters 6-digit code
4. App calls `verifyEmailOtp`
5. Function returns a Firebase custom token
6. App calls `signInWithCustomToken`

Mobile path:

1. User enters phone with country code (default `+91`)
2. OTP sent by SMS
3. User enters code
4. Firebase Phone Auth signs them in

After either path, if `users/{uid}` does not exist, show Complete Profile.

### 9.2 Why OTP needs hosting

Firebase Auth can send **SMS OTP** by itself. Firebase Auth does **not** send a 6-digit **email OTP**. Email passwordless in Firebase is a magic link, which is clumsy on phones.

So email OTP needs a small server:

1. Generate code
2. Hash and store it
3. Email it
4. Verify it
5. Mint a Firebase custom token

That server is a Cloud Function. Secrets stay in Google Secret Manager / Functions secrets.

### 9.3 OTP security rules

- 6 digits, cryptographically random
- Hash with HMAC-SHA256 and a server secret
- Expire in 5 minutes
- Single use
- Max 5 verify attempts, then lock the challenge
- Resend cooldown: 30 seconds, then 60, then 120
- Max 5 sends per destination per hour
- Max 20 sends per IP per hour
- Generic error messages (“Invalid or expired code”)
- Log send/verify counts, never log the code

### 9.4 Session security

- Firebase Auth ID tokens on every callable
- App Check on Android so random scripts cannot hit Functions
- Logout clears local session and FCM token association

### 9.5 Account linking

If a person later adds the other identifier (email user adds phone, or the reverse), link both to the same `uid`. v1 can ship with one identifier per account and add linking in v1.1.

---

## 10. Session time rules

Use server time, never only the phone clock.

| Now vs session | Status | Listener action | Creator action |
| --- | --- | --- | --- |
| `now < joinOpensAt` | Upcoming | Notify me | Edit / Cancel / wait |
| `joinOpensAt <= now <= endsAt` | Live | Join call | Start / Join call |
| `now > endsAt` | Ended | View summary only | View summary only |
| Creator cancelled | Cancelled | Hidden or marked cancelled | — |

A scheduled Function runs every minute:

- mark sessions `live` when `joinOpensAt` is reached
- mark sessions `ended` when `endsAt` is reached
- send due reminder pushes

The app also computes status locally for snappy UI, then trusts the server on Join.

### Timezone

- Creator picks date and time in **their** local timezone
- App converts to UTC before save
- Every listener sees the slot in **their** local timezone
- Store `timeZone` of the creator for audit, display from UTC

### Overlap

A creator cannot host two overlapping sessions. Listeners may set reminders for overlapping sessions; joining one is their choice.

---

## 11. Reminders (“Notify me”)

Two layers, so a reminder still fires if one path fails.

### Layer A — on device (fast, free)

When the user taps **Notify me**:

1. Save reminder in Firestore
2. Schedule WorkManager / exact alarm for `startsAt` (and T-10)
3. Ask for notification permission (Android 13+)

### Layer B — server push (reliable)

A scheduled Function finds due reminders and sends FCM:

- Title: session name
- Body: “Starts now. Tap to join.”
- Data: `sessionId`

Tapping the notification opens Session detail. If the window is open, Join is enabled.

If the user turns Notify off, cancel both the local alarm and the Firestore reminder.

---

## 12. Cloud Functions (v1)

| Function | Trigger | Job |
| --- | --- | --- |
| `requestEmailOtp` | HTTPS callable | Create challenge, send email |
| `verifyEmailOtp` | HTTPS callable | Check code, return custom token |
| `createSession` | HTTPS callable | Validate creator, mint Meet link, write session |
| `updateSession` | HTTPS callable | Edit upcoming session; refresh calendar event |
| `cancelSession` | HTTPS callable | Cancel session and reminders |
| `joinSession` | HTTPS callable | Time-gate and return Meet URI |
| `setReminder` | HTTPS callable | Create reminder |
| `clearReminder` | HTTPS callable | Delete reminder |
| `tickSessions` | every 1 minute | Update live/ended, send due FCM |
| `onUserCreate` | Auth trigger | Optional profile bootstrap |

`joinSession` checks:

1. Auth present
2. App Check present
3. Session exists and is not cancelled
4. Server time is inside `[joinOpensAt, endsAt]`
5. Private Meet doc exists

Then it returns `{ meetingUri }`. The app opens Meet.

---

## 13. Security and privacy

| Risk | Control |
| --- | --- |
| Meet link leak | Private subcollection + `joinSession` time gate |
| Early join | Server time window |
| OTP brute force | Hash, expiry, attempt cap, rate limit |
| Fake clients | Firebase App Check + Play Integrity |
| Role spoofing | Role read from Firestore on server; client role is display only |
| Session hijack of another creator | `creatorId == auth.uid` on write Functions |
| Spam sessions | Creator-only create; daily create cap |
| PII | Store email/phone only as needed; no public phone numbers |
| Secrets in APK | No provider API keys in the Android app |
| Notification abuse | Reminders only for signed-in users, one per session |

Firestore rules sketch:

- `users/{uid}`: owner read/write of own profile fields; role changes allowed for self
- `sessions`: signed-in read of public fields; writes only through Functions
- `sessions/*/private/*`: deny client reads
- `otpChallenges`: deny all client access
- `reminders`: owner read; writes through Functions

Community safety for v1.1:

- Report session
- Block creator
- Admin disable account

---

## 14. What we must host vs what stays free

### 14.1 Must host / must create accounts

| Thing | Why | Where |
| --- | --- | --- |
| Firebase project | Auth, database, push, functions | Firebase Console |
| Cloud Functions | Email OTP, Meet minting, join gate, reminder cron | Firebase / Google Cloud |
| Firestore | Users, sessions, reminders | Firebase |
| Email sender | Deliver email OTP | Brevo or Resend |
| Google Cloud OAuth client | Creator connects Google Calendar / Meet | Google Cloud Console |
| Android SHA-1 / SHA-256 | Firebase + Google Sign-In | Firebase project settings |
| Privacy policy URL | Play Store + Google OAuth consent | GitHub Pages or Firebase Hosting |
| Play Console (to publish) | Public Android distribution | Google Play, one-time fee |

Optional but recommended:

| Thing | Why |
| --- | --- |
| Custom domain for auth emails | Better inbox delivery |
| Firebase Hosting | Privacy policy + OAuth redirect pages |
| Crashlytics | Production crash reports |

### 14.2 Free to use at MVP scale

| Service | Free allowance (approx.) | Enough for |
| --- | --- | --- |
| Firebase Auth email/custom token | Free on Spark/Blaze within MAU limits | Early users |
| Firestore | 1 GiB storage, 50K reads/day, 20K writes/day | Small community |
| FCM push | Free, no per-message fee | Reminders |
| Crashlytics, Analytics, App Check | Free | Yes |
| Cloud Functions on Blaze | 2M calls/month free, then cheap | OTP + join + cron |
| Google Calendar API | Free quota far above MVP | Meet link creation |
| Google Meet for attendees | Free to join | Listeners |
| Brevo email | 300 emails/day | Early email OTP |
| Resend email | 100 emails/day | Dev / very small launch |
| Android Studio, emulator, debug APK | Free | Development |
| GitHub | Free private repo | Source |

### 14.3 Paid or card-required

| Item | Cost reality | Notes |
| --- | --- | --- |
| Firebase **Blaze** plan | Card on file; $0 if you stay in free quotas | **Required** for Cloud Functions and for Firebase SMS |
| Firebase Phone Auth SMS | About **$0.07 per SMS to India** (Google rate; confirm in console) | First ~10 SMS/day often free on Blaze; still needs billing |
| MSG91 SMS (India) | About **₹0.16–₹0.25 per SMS** + 18% GST | Cheaper for India; needs **DLT** registration |
| TRAI DLT (India SMS) | Registration + template approval, days of wait | Required for reliable India OTP SMS |
| Google Play developer | **$25 one-time** | Needed to publish |
| Longer Meet calls | Paid Google One or Workspace on the **host** account | Free Gmail group calls stop at 60 minutes |
| Domain name | ~₹800–₹1500/year | Optional for v1 |

### 14.4 Practical cost path

**Phase A — build and demo (near ₹0)**

- Firebase Spark for Auth email experiments, Firestore, FCM
- Debug APK installed on phones
- Creator pastes a Meet link **or** we test Calendar minting with one Google account
- Email OTP can wait; use Firebase email/password only on a throwaway branch if Functions are not up yet

**Phase B — real OTP + Meet minting (card on Firebase Blaze, spend cap ₹0–low)**

- Upgrade Firebase to Blaze
- Set a budget alert at $1 / $5
- Deploy Functions
- Brevo free email OTP
- Phone login still optional

**Phase C — public launch**

- Play Console $25
- Privacy policy
- SMS OTP if mobile login is required on day one
- Budget alerts stay on

### 14.5 Recommended free-first login rollout

To keep the first public version cheap and legal:

1. **v1 login: Email OTP** (Brevo free + Functions)
2. **v1.1 login: Mobile OTP** after DLT + SMS budget
3. Password login only if you still want it as a fallback

This matches “email or mobile” as the product goal, and ships email first because SMS in India is the paid, compliance-heavy part.

If you want **mobile login on day one**, budget SMS from the start and complete DLT before launch.

---

## 15. Google / Firebase setup checklist

Do these in order when we start building.

1. Create Firebase project `sloka-prod` (and later `sloka-dev`)
2. Add Android app `com.example.sloka` (later change to a real id such as `com.sloka.app` **before** Play upload)
3. Download `google-services.json` into `app/`
4. Enable Firestore in production mode, region `asia-south1` (Mumbai) if users are in India
5. Enable Authentication
6. Enable Cloud Messaging
7. Enable App Check with Play Integrity
8. Upgrade to Blaze, set budget alerts
9. Create Google Cloud OAuth consent screen
10. Add Calendar scope
11. Create Android OAuth client with SHA-1
12. Create Brevo account, verify sender, store API key as a Function secret
13. Write privacy policy: email, phone, reminders, Meet join
14. Add test users on the OAuth consent screen while the app is unverified

OAuth consent stays in **Testing** until Google verification. Testing mode allows a limited set of Google accounts. Fine for development. Production needs verification because Calendar is a sensitive scope.

---

## 16. Android permissions

| Permission | Why |
| --- | --- |
| `INTERNET` | Firebase, Meet links |
| `POST_NOTIFICATIONS` | Reminders |
| `SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM` | On-time session alerts |
| `RECEIVE_BOOT_COMPLETED` | Restore local reminders after reboot |
| `VIBRATE` | Notification feedback |

No contacts, no microphone, no camera in Sloka itself. Meet asks for mic/camera when the call opens.

---

## 17. Edge cases the app must handle

| Case | Behavior |
| --- | --- |
| Meet app missing | Open Meet in browser |
| User offline on Join | Show retry; do not open a stale link |
| Session cancelled after reminder set | Push “Session cancelled”; clear reminder |
| Creator changes time | Update reminders; notify people who opted in |
| Creator Google token expired | Ask creator to reconnect before create |
| Meet mint fails | Let creator paste a Meet URL as fallback |
| Clock skew on phone | Join uses server check in `joinSession` |
| User taps Join 6 minutes early | Button stays disabled; show countdown |
| User taps Join after end | Session ended |
| OTP email in spam | Resend + “check spam” copy |
| SMS delay | Resend cooldown + support text |
| Two devices, same account | Both can join; Meet counts devices toward the 100 cap |
| Notification permission denied | In-app banner; reminder still saved server-side |
| Free Meet 60-minute cutoff | Creator warning at create time |

---

## 18. Build phases

We implement in this order so each phase is usable.

### Phase 0 — Foundation

- [x] Saffron theme, disable dynamic color
- [x] Navigation shell
- [x] Firebase project wiring
- [x] Empty Home / Login placeholders

**Done when:** app opens with saffron branding and Firebase connected.

### Phase 1 — Auth

- Email or Mobile chooser UI
- Email OTP Functions + Brevo
- Profile + role selection
- Persist login

**Done when:** a new user can sign in with email OTP and land on Home as Listener or Creator.

Mobile OTP can be UI-complete and feature-flagged until SMS is funded.

### Phase 2 — Sessions without auto Meet

- Creator create/edit/cancel
- Home lists: Live / Upcoming / Past
- Session detail
- Fallback: creator pastes Meet link
- Join window UI

**Done when:** a listener can see a named session and the correct button for time.

### Phase 3 — Meet mint + gated join

- Creator Google connect
- `createSession` mints Meet via Calendar API
- `joinSession` returns link only in window
- Open Meet intent

**Done when:** creator publishes a session and a listener joins Meet only during the slot.

### Phase 4 — Notify me

- Notification permission
- Local alarms
- FCM from `tickSessions`
- Deep link into session detail

**Done when:** upcoming session → Notify me → notification at start → Join.

### Phase 5 — Hardening

- App Check
- Rate limits
- Crashlytics
- Empty/error/offline states
- 60-minute Meet warning
- Privacy policy
- Internal testing track

**Done when:** two real phones can run the full loop without debug tools.

### Phase 6 — Launch extras (after core loop)

- Mobile OTP + DLT
- Role switch
- Report / block
- Dark theme
- Regional language strings
- iOS (separate project)

---

## 19. Suggested v1 acceptance tests

1. New user signs in with email OTP and chooses Listener.
2. New user signs in and chooses Creator.
3. Creator creates “Evening Bhagavad Gita Talk” for 7:00–8:00 PM.
4. Listener sees that exact name on Home.
5. Before 6:55 PM, listener sees **Notify me**, not Join.
6. Notify me schedules a reminder; notification arrives at start.
7. At 6:55 PM, Join opens the Meet call.
8. After 8:00 PM, Join is gone and session is in Past.
9. Meet URL is absent from list API responses before the window.
10. Signed-out user cannot list sessions.
11. Listener cannot create a session.
12. App colors stay saffron on a phone with Material You wallpaper theming.

---

## 20. Open choices for us to confirm

These do not block writing the plan. They do affect Phase 1–3.

1. **Launch login:** Email OTP first, Mobile OTP in v1.1? Or both on day one?
2. **Password:** Drop password for v1 and use OTP only?
3. **Meet creation:** Auto-create via creator Google connect, with paste-link fallback?
4. **Default session length:** 60 minutes because of free Meet limits?
5. **Audience region:** India-first (`+91`, `asia-south1`, DLT later)?
6. **App id:** Keep `com.example.sloka` for debug, or pick a permanent id now?
7. **Minimum age / community rules:** any moderation needed at launch?

Recommended defaults if we start immediately:

- Email OTP first
- OTP only, no password in v1
- Auto Meet + paste fallback
- 60-minute default
- India-first
- Choose a permanent application id before the first Play upload

---

## 21. What we will build first in code

When you say go, Phase 0 + Phase 1 start in this repo:

1. Saffron theme (`#FF7A1A`) and warm background
2. Navigation: Splash → Login → OTP → Role → Home
3. Firebase dependencies
4. Placeholder Home with Live / Upcoming
5. `PLAN.md` stays the checklist; we tick phases as they land

Backend Functions and Meet minting follow as soon as the Firebase project exists. You will need to create that Firebase project (or give access) because it lives in your Google account.

---

## 22. One-page summary

Sloka is a saffron-themed Android app for scheduled devotional talks. Users sign in with email or mobile, pick Creator or Listener, and see named sessions with time slots. Creators host on **Google Meet**; Sloka stores the schedule and opens Meet at the right time. Upcoming sessions get **Notify me**. Meet links stay hidden until the join window.

**Host:** Firebase (Auth, Firestore, Functions, FCM), an email OTP provider, Google OAuth for Meet links, and later SMS + Play Console.

**Free at small scale:** Firestore, FCM, Calendar API, Meet joining, Brevo email, Functions free quota.

**Paid when needed:** Firebase Blaze card, SMS OTP, Play $25, longer Meet calls on the host Google account.

Next step: Phase 1 auth — email OTP, profile, and Creator / Listener role.
