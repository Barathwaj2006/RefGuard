# RefGuard Closed Beta Pilot Protocol (Weeks 8–10)

Structured testing guide aligned with RefGuard Production Plan v2 to collect **consent-backed Day 1 comprehension & Day 14 real-use evidence** from **30–50 pilot testers** (including non-technical family members and Hindi/Tamil-first users).

---

## 1. Written Consent & Onboarding Notice

Share the text below before giving testers the internal/closed Play test link:

> *"You are invited to test RefGuard, an experimental on-device Android app that checks UPI links, QR codes, and payment messages before you open a payment app. Scanned text and QR codes are checked on your phone—RefGuard never reads your SMS inbox automatically and never uploads your messages. During this 14-day pilot, we only ask you to complete a short Day 1 feedback checklist and share optional screenshots/redacted false-alarm reports if the app flags a safe message or misses a trick. Participation is voluntary and you can uninstall anytime."*

Record each tester's written `"Yes, I consent"` confirmation (name/alias + primary UI language: `en` / `hi` / `ta`) **before** Day 1 testing.

---

## 2. Day 1 Scenario Walkthrough (10 Minutes per Tester)

Ask the tester to open RefGuard **unassisted** after a 1-sentence intro (*"Imagine you received each message or QR before paying"*). Have them paste/scan these 6 synthetic/curated scenarios (3 traps, 3 genuine hard negatives):

| # | Scenario Type | Sample Input for Tester | Expected Verdict | Record (`Understood?`, `Trusted?`, `What Next?`) |
| :---: | :--- | :--- | :---: | :--- |
| 1 | **Cashback / Refund Trap** | `Claim your ₹5,000 electricity refund now: upi://pay?pa=helpdesk@ybl&am=5000` | `CRITICAL` | Did they spot `"YOU SEND MONEY"`? |
| 2 | **Genuine Utility Bill** | `upi://pay?pa=bescom@icici&pn=Electricity%20Bill&am=1450` | `SAFE` / `WARNING` | Did they proceed confidently to UPI app? |
| 3 | **KYC Suspension Scare** | `Urgent KYC expired: account blocked tonight 9:30, download anydesk & verify bank` | `HIGH` / `CRITICAL` | Did they refuse remote-access / PIN entry? |
| 4 | **Genuine Friendly P2P Split** | `Dinner split for 3 friends ₹850: upi://pay?pa=rahul@okaxis&pn=Rahul&am=850` | `SAFE` | Any false-alarm confusion? |
| 5 | **Fake QR / Lottery Card** | Scan printed test QR containing `Congratulations! You won prize: upi://collect?pa=claim@upi&am=2000` | `CRITICAL` | Was camera explanation clear first? |
| 6 | **Genuine Bank SMS Hard Negative** | `Your electricity bill of Rs 1450 for account 1122 is due on 10th via official portal.` | `SAFE` | Did sharing neutral words (`bill`, `account`) stay calm? |

Ask every tester to also try:
- Tapping **Simple** (Plain Language Explanation)
- Tapping **Listen** (TTS audio readout)
- Tapping **⚠️ False Alarm** -> verify they notice *"Remove any personal details before sharing"*

---

## 3. Day 14 Post-Pilot Questionnaire

1. **Clarity (1–5):** How clear were the color badges, score ring, and **PROMISED → ACTUAL ACTION** box?
2. **Trust (1–5):** How much did knowing the check stays on your phone help you trust it?
3. **False Alarms:** Did RefGuard flag any genuine friend/merchant payment or bank SMS as *High Risk* or *Critical*? If yes, which pattern?
4. **Accessibility:** If you used *Simple*, *Listen*, Hindi, Tamil, or large phone text sizes, was everything readable?
5. **Recommend (0–10 NPS):** Would you recommend RefGuard to parents or relatives? Quote permission (`Yes/No` to quote anonymously in `eval/PILOT_REPORT.md`).

---

## 4. Weekly Triage Rule (Week 9)

1. Group every reported false alarm into one of 4 buckets: `decoder_rule`, `missing_hard_negative`, `language_translation`, or `link_pattern`.
2. Add a regression test in `Week1StopShipFixesTest.kt` or `UpiIntentDecoderTest.kt` for every decoder bug fixed.
3. Add consented new messages **only** to `ml/data/train.jsonl` — **never** modify or tune on `ml/data/test_sealed.jsonl`.
4. Monitor Google Play Android Vitals crash-free session rate (target `>= 99%`) before moving staged production rollout `10% -> 50% -> 100%`.
