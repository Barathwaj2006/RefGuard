"""Build scrubbed, balanced, template-grouped Indian UPI/SMS scam dataset splits."""

from __future__ import annotations

import argparse
import hashlib
import json
import random
from pathlib import Path
from typing import Any

from scrub_pii import has_unscrubbed_pii, scrub_pii
from text_normalizer import normalize_text

SEED = 20261201

AMOUNTS = [
    "49", "99", "149", "249", "320", "499", "650", "840", "980", "1250",
    "1450", "1850", "1999", "2450", "2500", "3200", "3450", "4500", "4999",
    "5000", "6800", "7500", "9999", "12000", "15000",
]
DATES = [
    "10-Dec", "12-Dec", "15-Dec", "18-Dec", "20-Dec", "24-Dec",
    "tonight 9:30 PM", "today 8 PM", "within 2 hours", "by 6 PM",
    "within 24 hours", "tomorrow morning",
]
BANKS = ["SBI", "HDFC", "ICICI", "Axis", "Kotak", "PNB", "Canara", "IOB", "BOB", "Union Bank"]
UTILITIES = ["BESCOM", "MSEDCL", "TANGEDCO", "TPDDL", "MSEB", "Torrent Power", "Adani Gas", "BWSSB", "CESC"]
COURIERS = ["India Post", "BlueDart", "Delhivery", "DTDC", "Speed Post", "Ekart", "XpressBees"]
MERCHANTS = [
    "Swiggy", "Zomato", "BigBasket", "DMart", "Apollo Pharmacy", "Reliance Fresh",
    "BookMyShow", "Blinkit", "Zepto", "IRCTC", "RedBus", "Nykaa",
]
UPI_APPS = ["GPay", "PhonePe", "Paytm", "BHIM", "Cred", "Amazon Pay"]
CITIES = ["Chennai", "Bengaluru", "Mumbai", "Delhi", "Pune", "Hyderabad", "Coimbatore", "Madurai", "Jaipur"]
SPLIT_REASONS = ["Dinner", "Snacks", "Cab", "Groceries", "Coffee", "Movie", "Rent", "Electricity", "Books", "Pharmacy"]
SHORT_PATHS = ["kyc89", "bill24", "claim9", "track7", "verify3", "pay55", "offer11", "desk4", "fast2", "win8"]
BAD_DOMAINS = [
    "kyc-update-alert.xyz",
    "ebill-desk-online.top",
    "indiapost-redelivery.click",
    "reward-claim-center.icu",
    "fast-refund-portal.work",
    "bank-verify-support.link",
    "upi-cashback-verify.tk",
    "parcel-customs-fee.rest",
]
SHORTENERS = ["bit.ly", "tinyurl.com", "cutt.ly", "rb.gy", "is.gd"]


def _apply_obfuscation(text: str, rng: random.Random, prob: float = 0.22) -> str:
    if rng.random() > prob:
        return text
    mode = rng.choice(["space_kyc", "dot_pin", "zw_word", "case_mix"])
    if mode == "space_kyc" and "KYC" in text:
        return text.replace("KYC", "k y c", 1)
    if mode == "dot_pin" and "PIN" in text:
        return text.replace("PIN", "p.i.n", 1)
    if mode == "zw_word":
        for word in ["refund", "cashback", "blocked", "electricity", "reward", "verify", "prize"]:
            if word in text.lower():
                idx = text.lower().find(word)
                orig = text[idx : idx + len(word)]
                obf = orig[:2] + "\u200b" + orig[2:]
                return text[:idx] + obf + text[idx + len(word) :]
    if mode == "case_mix":
        return text.upper() if rng.random() < 0.5 else text.lower()
    return text


def _train_val_specs() -> list[dict[str, Any]]:
    return [
        # ── SCAMS: INVERTED INTENT ─────────────────────────────
        {
            "cluster": "scam_inv_en_1",
            "label": "SCAM",
            "scam_type": "inverted_intent",
            "language": "en",
            "source": "advisory_pattern",
            "templates": [
                "Claim your Rs {amt} {util} subsidy refund now: upi://pay?pa={vpa}&pn=RefundDesk&am={amt}&cu=INR",
                "Congratulations! You won Rs {amt} {app} cashback prize. Tap to receive money in {bank}: upi://pay?pa={vpa}&pn=Cashback&am={amt}",
                "Marketplace buyer from {city} sent Rs {amt} advance payment. Open link to accept funds: upi://pay?pa={vpa}&am={amt}&tn=AcceptPayment",
                "Approved tax refund of Rs {amt} via {bank}. Enter UPI PIN on link to receive amount: upi://pay?pa={vpa}&am={amt}&tn=RefundCredit",
            ],
        },
        {
            "cluster": "scam_inv_en_2",
            "label": "SCAM",
            "scam_type": "inverted_intent",
            "language": "en",
            "source": "advisory_pattern",
            "templates": [
                "Overpayment of Rs {amt} sent to you by mistake from {city}. Approve collect request to settle or receive cashback: upi://collect?pa={vpa}&am={amt}&tn=ClaimRefund",
                "Your {bank} festive reward voucher Rs {amt} on {app} is ready. Open link and confirm PIN to credit bank: upi://pay?pa={vpa}&am={amt}",
                "Hello, your {merchant} order refund Rs {amt} failed. Scan QR or tap link to receive instant credit: upi://pay?pa={vpa}&am={amt}&tn=InstantRefund",
            ],
        },
        {
            "cluster": "scam_inv_hi_1",
            "label": "SCAM",
            "scam_type": "inverted_intent",
            "language": "hi",
            "source": "advisory_pattern",
            "templates": [
                "बधाई हो! {app} से आपको {amt} रुपये का कैशबैक इनाम मिला है। {bank} खाते में पैसे प्राप्त करने के लिए लिंक खोलें: upi://pay?pa={vpa}&am={amt}&tn=CashbackClaim",
                "आपका {util} का {amt} रुपये का रिफंड तैयार है। बैंक में पैसे लेने के लिए UPI पिन डालें: upi://pay?pa={vpa}&am={amt}&tn=Refund",
                "{city} खरीदार ने {amt} रुपये एडवांस भेजे हैं, पैसे स्वीकार करने के लिए पिन दर्ज करें: upi://pay?pa={vpa}&am={amt}&tn=Receive",
            ],
        },
        {
            "cluster": "scam_inv_hinglish_1",
            "label": "SCAM",
            "scam_type": "inverted_intent",
            "language": "hinglish",
            "source": "synthetic",
            "templates": [
                "Bhai {app} pe aapka Rs {amt} cashback reward aa gaya hai, {bank} me receive karne ke liye link open karo: upi://pay?pa={vpa}&am={amt}&tn=ClaimReward",
                "{city} se OLX payment Rs {amt} bheja hai, account me lene ke liye PIN daal ke approve karo: upi://pay?pa={vpa}&am={amt}&tn=ReceiveMoney",
                "{merchant} ka Rs {amt} refund pending hai, turant claim karne ke liye UPI link khole: upi://pay?pa={vpa}&am={amt}&tn=Refund",
            ],
        },
        {
            "cluster": "scam_inv_ta_1",
            "label": "SCAM",
            "scam_type": "inverted_intent",
            "language": "ta",
            "source": "advisory_pattern",
            "templates": [
                "வாழ்த்துக்கள்! {app} மூலம் உங்களுக்கு ரூ {amt} கேஷ்பேக் பரிசு கிடைத்துள்ளது. {bank} கணக்கில் பணத்தை பெற லிங்கை அழுத்தவும்: upi://pay?pa={vpa}&am={amt}&tn=CashbackPrize",
                "உங்கள் {util} ரூ {amt} ரீஃபண்ட் தொகையை வங்கியில் பெற UPI பின் உள்ளிடவும்: upi://pay?pa={vpa}&am={amt}&tn=RefundClaim",
                "{city} வாடிக்கையாளர் ரூ {amt} முன்பணம் அனுப்பியுள்ளார், பெற பின் உள்ளிடவும்: upi://pay?pa={vpa}&am={amt}&tn=Accept",
            ],
        },
        {
            "cluster": "scam_inv_tanglish_1",
            "label": "SCAM",
            "scam_type": "inverted_intent",
            "language": "tanglish",
            "source": "synthetic",
            "templates": [
                "Unga {bank} account ku {app} Rs {amt} cashback reward vandhuruku, receive panna PIN podunga: upi://pay?pa={vpa}&am={amt}&tn=ClaimCashback",
                "{city} OLX advance Rs {amt} anupitten, bank la credit aaga intha link click panni accept pannunga: upi://pay?pa={vpa}&am={amt}&tn=Receive",
                "{merchant} refund Rs {amt} ready ah iruku, claim panna UPI pin enter pannunga: upi://pay?pa={vpa}&am={amt}&tn=Refund",
            ],
        },
        # ── SCAMS: KYC & UTILITY COERCION ──────────────────────
        {
            "cluster": "scam_kyc_en_1",
            "label": "SCAM",
            "scam_type": "kyc_coercion",
            "language": "en",
            "source": "advisory_pattern",
            "templates": [
                "URGENT {util} {city} NOTICE: Electricity power cut will occur {date} due to unpaid bill update. Call {phone} or pay Rs {amt}: https://{bad_domain}/pay",
                "Dear customer, your {bank} account will be suspended {date} because KYC expired. Update PAN and share OTP now: https://{bad_domain}/kyc",
                "SIM card block warning in {city}! Your mobile KYC failed. Download AnyDesk quick support immediately and call {phone} for Rs {amt} fee.",
            ],
        },
        {
            "cluster": "scam_kyc_en_2",
            "label": "SCAM",
            "scam_type": "kyc_coercion",
            "language": "en",
            "source": "advisory_pattern",
            "templates": [
                "{bank} Compliance Alert: Penalty charges of Rs {amt} and legal notice will be issued {date} unless urgent verification is completed at https://{shortener}/{path}",
                "{util} officer {city}: Your meter update is incomplete. Clear Rs {amt} before {date} via https://{bad_domain}/meter or face disconnection.",
            ],
        },
        {
            "cluster": "scam_kyc_hi_1",
            "label": "SCAM",
            "scam_type": "kyc_coercion",
            "language": "hi",
            "source": "advisory_pattern",
            "templates": [
                "चेतावनी: आपका {bank} खाता ({city}) KYC अपडेट न होने के कारण {date} बंद हो जाएगा। तुरंत लिंक पर पैन और OTP दर्ज करें: https://{bad_domain}/verify",
                "{util} सूचना: बकाया {amt} रुपये बिल के कारण {date} बिजली कनेक्शन काट दिया जाएगा। तुरंत {phone} पर संपर्क करें: https://{shortener}/{path}",
            ],
        },
        {
            "cluster": "scam_kyc_hinglish_1",
            "label": "SCAM",
            "scam_type": "kyc_coercion",
            "language": "hinglish",
            "source": "synthetic",
            "templates": [
                "Aapka {bank} account KYC expire ho gaya hai, {date} block ho jayega. Turant verify kare: https://{bad_domain}/kyc ya call {phone}",
                "{util} bijli bill Rs {amt} update nahi hua to {date} power cut hoga, officer {phone} pe baat karo aur AnyDesk download karo.",
                "{city} {bank} alert: PAN card update na hone pe Rs {amt} penalty lagegi, link pe OTP bhejo: https://{shortener}/{path}",
            ],
        },
        {
            "cluster": "scam_kyc_ta_1",
            "label": "SCAM",
            "scam_type": "kyc_coercion",
            "language": "ta",
            "source": "advisory_pattern",
            "templates": [
                "அவசர அறிவிப்பு: உங்கள் {bank} வங்கி கணக்கு ({city}) KYC காலாவதியாகிவிட்டது. கணக்கு முடக்கப்படுவதை தவிர்க்க {date} முன் OTP பகிரவும்: https://{bad_domain}/kyc",
                "{util} மின்சார வாரியம்: ரூ {amt} நிலுவை காரணமாக {date} மின் இணைப்பு துண்டிக்கப்படும். உடனே {phone} அழைக்கவும்: https://{shortener}/{path}",
            ],
        },
        {
            "cluster": "scam_kyc_tanglish_1",
            "label": "SCAM",
            "scam_type": "kyc_coercion",
            "language": "tanglish",
            "source": "synthetic",
            "templates": [
                "Unga {bank} account kyc expire aayiduchu, {date} block aagum. Udane PAN card update pannunga: https://{bad_domain}/kyc",
                "{util} current bill Rs {amt} pending iruku, {date} power cut pannuvom. Officer {phone} call panni TeamViewer install pannunga.",
                "{city} {bank} alert: card block aagama iruka udane https://{shortener}/{path} la OTP podunga.",
            ],
        },
        # ── SCAMS: TASK / JOB PONZI ────────────────────────────
        {
            "cluster": "scam_task_en_1",
            "label": "SCAM",
            "scam_type": "task_job",
            "language": "en",
            "source": "advisory_pattern",
            "templates": [
                "Part-time work from home job in {city}! Earn Rs {amt} daily income liking YouTube videos and rating {merchant}. Join Telegram and pay VIP deposit: upi://pay?pa={vpa}&am=500",
                "Daily salary Rs {amt} for simple Telegram review tasks on {app}. Pay refundable registration fee now before {date}: https://{shortener}/{path}",
            ],
        },
        {
            "cluster": "scam_task_hinglish_1",
            "label": "SCAM",
            "scam_type": "task_job",
            "language": "hinglish",
            "source": "synthetic",
            "templates": [
                "{city} me ghar baithe part time job se roz Rs {amt} kamaye! {merchant} video like task complete karo aur Telegram pe deposit bhejo: upi://pay?pa={vpa}&am=500",
                "Telegram review task karke daily Rs {amt} salary pao on {app}, registration fee pay karo: https://{bad_domain}/{path}",
            ],
        },
        {
            "cluster": "scam_task_tanglish_1",
            "label": "SCAM",
            "scam_type": "task_job",
            "language": "tanglish",
            "source": "synthetic",
            "templates": [
                "{city} la veetla irundhe daily Rs {amt} earn pannalam! YouTube video like panni Telegram task mudichu {app} la deposit anupunga: upi://pay?pa={vpa}&am=500",
                "{merchant} rating task part time job Rs {amt} daily income, Telegram join panni fee pay pannunga: https://{shortener}/{path}",
            ],
        },
        # ── SCAMS: REWARD / LOTTERY ────────────────────────────
        {
            "cluster": "scam_rew_en_1",
            "label": "SCAM",
            "scam_type": "reward_lottery",
            "language": "en",
            "source": "advisory_pattern",
            "templates": [
                "Lucky draw winner in {city}! Your {app} number won Rs {amt} mega prize. Pay processing fee Rs 499 before {date}: https://{bad_domain}/prize",
                "Scratch card unlocked Rs {amt} {merchant} festive gift bonus! Enter UPI PIN to claim reward: https://{shortener}/{path}",
            ],
        },
        {
            "cluster": "scam_rew_hi_1",
            "label": "SCAM",
            "scam_type": "reward_lottery",
            "language": "hi",
            "source": "advisory_pattern",
            "templates": [
                "लकी ड्रा विजेता! {city} में आपने {app} से {amt} रुपये का बंपर इनाम जीता है। पुरस्कार राशि {date} तक पाने के लिए लिंक खोलें: https://{bad_domain}/winner",
                "बधाई! {merchant} स्क्रैच कार्ड में {amt} रुपये जीते हैं, क्लेम करने के लिए यहां जाएं: https://{shortener}/{path}",
            ],
        },
        # ── SCAMS: PHISHING / COURIER / APK ────────────────────
        {
            "cluster": "scam_phish_en_1",
            "label": "SCAM",
            "scam_type": "phishing_link",
            "language": "en",
            "source": "advisory_pattern",
            "templates": [
                "{courier} ({city}): Your parcel is on hold due to incomplete address. Pay Rs {amt} redelivery fee before {date}: https://{bad_domain}/track",
                "Customs clearance penalty charges pending on {courier} parcel. Verify {bank} details immediately at https://{shortener}/{path}",
                "{bank} customer care support: Download verification APK app to reverse failed {app} transaction Rs {amt}: https://{bad_domain}/support.apk",
            ],
        },
        {
            "cluster": "scam_phish_ta_1",
            "label": "SCAM",
            "scam_type": "phishing_link",
            "language": "ta",
            "source": "advisory_pattern",
            "templates": [
                "{courier} ({city}): முகவரி சரியில்லாததால் உங்கள் பார்சல் நிறுத்தப்பட்டுள்ளது. ரூ {amt} கட்டணம் {date} முன் செலுத்தவும்: https://{bad_domain}/parcel",
                "{bank} வாடிக்கையாளர் சேவை: தோல்வியடைந்த {app} பணத்தை திரும்பப் பெற இந்த லிங்கில் APK நிறுவவும்: https://{shortener}/{path}",
            ],
        },
        # ── GENUINE HARD NEGATIVES ─────────────────────────────
        {
            "cluster": "gen_hn_bill_en_1",
            "label": "GENUINE",
            "scam_type": "genuine_bill",
            "language": "en",
            "source": "genuine_hard_negative",
            "is_hard_negative": True,
            "templates": [
                "upi://pay?pa={vpa}&pn={util}%20Bill&am={amt}&cu=INR&tn=Monthly%20Electricity%20Bill",
                "{util} {city} Reminder: Your monthly electricity bill of Rs {amt} is due on {date}. Pay via official {util} portal or {app} BBPS.",
                "Dear Consumer, {util} bill for Account <ACCOUNT> in {city} amount Rs {amt} due {date}. Ignore if already paid.",
            ],
        },
        {
            "cluster": "gen_hn_bank_en_1",
            "label": "GENUINE",
            "scam_type": "genuine_transactional",
            "language": "en",
            "source": "genuine_hard_negative",
            "is_hard_negative": True,
            "templates": [
                "{bank} Bank: Rs {amt}.00 debited from A/C <ACCOUNT> via {app} UPI to <VPA> on {date}. If not done by you, report via {bank} official helpline.",
                "Your {bank} A/C <ACCOUNT> is credited with INR {amt}.00 via {app} Ref <ACCOUNT> in {city}. Available balance updated.",
                "{bank} Alert: Periodic KYC verification is due by {date}. Visit your {city} branch or official netbanking; bank never asks for OTP or UPI PIN.",
                "Your refund of Rs {amt} from {merchant} has been processed to {bank} account and will reflect by {date}. No PIN or click required.",
                "Cardholder alert: Earned Rs {amt} cashback reward points on {bank} card statement. Automatically adjusted next cycle.",
            ],
        },
        {
            "cluster": "gen_hn_otp_en_1",
            "label": "GENUINE",
            "scam_type": "genuine_otp",
            "language": "en",
            "source": "genuine_hard_negative",
            "is_hard_negative": True,
            "templates": [
                "Your {bank} OTP for {app} UPI setup is {otp4}10. Valid 5 mins. Do NOT share this OTP with anyone including bank staff.",
                "{courier} ({city}): Out for delivery on {date}. Share delivery OTP {otp4} only with the executive when collecting your parcel.",
            ],
        },
        {
            "cluster": "gen_hn_hi_1",
            "label": "GENUINE",
            "scam_type": "genuine_transactional",
            "language": "hi",
            "source": "genuine_hard_negative",
            "is_hard_negative": True,
            "templates": [
                "{bank} सूचना ({city}): आपके खाते <ACCOUNT> से {app} UPI द्वारा {amt} रुपये डेबिट हुए हैं। यदि आपने यह लेनदेन नहीं किया है तो बैंक को सूचित करें।",
                "आपका {merchant} रिफंड {amt} रुपये {bank} खाते में {date} तक जमा हो जाएगा। किसी लिंक पर क्लिक या पिन की आवश्यकता नहीं है।",
                "{util} बिल सूचना: {date} तक {amt} रुपये का बिजली बिल आधिकारिक ऐप से भरें।",
            ],
        },
        {
            "cluster": "gen_hn_hinglish_1",
            "label": "GENUINE",
            "scam_type": "genuine_transactional",
            "language": "hinglish",
            "source": "genuine_hard_negative",
            "is_hard_negative": True,
            "templates": [
                "{bank} update: {merchant} ka Rs {amt} refund original account me credit ho jayega {date} tak, koi UPI PIN nahi daalna hai.",
                "{util} {city} ka bijli bill Rs {amt} due hai {date} ko, official {app} BBPS se pay kar dena.",
            ],
        },
        {
            "cluster": "gen_hn_ta_1",
            "label": "GENUINE",
            "scam_type": "genuine_bill",
            "language": "ta",
            "source": "genuine_hard_negative",
            "is_hard_negative": True,
            "templates": [
                "{util} ({city}) அறிவிப்பு: உங்கள் மின் கட்டணம் ரூ {amt} செலுத்த வேண்டிய கடைசி தேதி {date}. அதிகாரப்பூர்வ {app} BBPS மூலம் செலுத்தவும்.",
                "{bank} வங்கி: உங்கள் கணக்கிலிருந்து ரூ {amt} {app} UPI மூலம் {merchant}-க்கு அனுப்பப்பட்டது. வங்கி ஒருபோதும் OTP அல்லது பின் கேட்காது.",
                "{merchant} ரீஃபண்ட் ரூ {amt} உங்கள் {bank} கணக்கில் {date}க்குள் வரவு வைக்கப்படும்; எந்த பின்னும் தேவையில்லை.",
            ],
        },
        {
            "cluster": "gen_hn_tanglish_1",
            "label": "GENUINE",
            "scam_type": "genuine_bill",
            "language": "tanglish",
            "source": "genuine_hard_negative",
            "is_hard_negative": True,
            "templates": [
                "{util} {city} electricity bill Rs {amt} due {date} ku iruku, official {app} BBPS la pay panniko.",
                "{merchant} refund Rs {amt} {bank} bank account ku automatic ah varum, PIN podavenam.",
            ],
        },
        # ── GENUINE STANDARD MERCHANT / P2P / DELIVERY ─────────
        {
            "cluster": "gen_merch_en_1",
            "label": "GENUINE",
            "scam_type": "genuine_transactional",
            "language": "en",
            "source": "genuine_hard_negative",
            "is_hard_negative": False,
            "templates": [
                "upi://pay?pa={vpa}&pn={merchant}&am={amt}&cu=INR&tn={reason}%20Order",
                "upi://pay?pa={vpa}&pn={city}KiranaStore&am={amt}&cu=INR&tn={reason}",
                "upi://pay?pa={vpa}&pn=PharmacyCare{city}&am={amt}&cu=INR&tn=Medicines",
            ],
        },
        {
            "cluster": "gen_p2p_en_1",
            "label": "GENUINE",
            "scam_type": "genuine_p2p",
            "language": "en",
            "source": "genuine_hard_negative",
            "is_hard_negative": False,
            "templates": [
                "upi://pay?pa={vpa}&pn=FriendPay&am={amt}&cu=INR&tn={reason}%20Split",
                "Hey, sending my {city} {reason} share via {app}: upi://pay?pa={vpa}&am={amt}&tn={reason}Share",
                "Monthly {reason} transfer via {bank} UPI for {date}: upi://pay?pa={vpa}&am={amt}&tn={reason}",
            ],
        },
        {
            "cluster": "gen_p2p_hinglish_1",
            "label": "GENUINE",
            "scam_type": "genuine_p2p",
            "language": "hinglish",
            "source": "genuine_hard_negative",
            "is_hard_negative": False,
            "templates": [
                "Kal ke {reason} ka split Rs {amt} is pe bhej dena ({app}): upi://pay?pa={vpa}&am={amt}&tn={reason}Split",
                "Bhai {city} me {reason} ke Rs {amt} {bank} UPI se bhej diye, check kar lena.",
            ],
        },
        {
            "cluster": "gen_p2p_tanglish_1",
            "label": "GENUINE",
            "scam_type": "genuine_p2p",
            "language": "tanglish",
            "source": "genuine_hard_negative",
            "is_hard_negative": False,
            "templates": [
                "Machan {reason} share Rs {amt} indha {app} QR la anupidu: upi://pay?pa={vpa}&am={amt}&tn={reason}",
                "{city} {reason} bill Rs {amt} send pannitten, {bank} check panniko.",
            ],
        },
        {
            "cluster": "gen_deliv_en_1",
            "label": "GENUINE",
            "scam_type": "genuine_delivery",
            "language": "en",
            "source": "genuine_hard_negative",
            "is_hard_negative": False,
            "templates": [
                "{courier} ({city}): Shipment AWB <ACCOUNT> worth Rs {amt} arrived at local hub for delivery {date}.",
                "{merchant}: Your {reason} order packed and handed over to {courier}. Track in official {merchant} app.",
            ],
        },
    ]


def _sealed_test_specs() -> list[dict[str, Any]]:
    # Completely distinct templates/cluster IDs unseen during train/val!
    return [
        {
            "cluster": "sealed_scam_inv_en",
            "label": "SCAM",
            "scam_type": "inverted_intent",
            "language": "en",
            "source": "advisory_pattern",
            "templates": [
                "Good news from {city}! A security deposit refund of Rs {amt} is awaiting transfer to {bank}. Authorize request with PIN: upi://pay?pa={vpa}&am={amt}&tn=DepositReturn",
                "Marketplace buyer paid Rs {amt} on {app}. Accept and enter secret PIN to deposit funds into your {bank} account: upi://collect?pa={vpa}&am={amt}&tn=CreditFunds",
            ],
        },
        {
            "cluster": "sealed_scam_inv_hi",
            "label": "SCAM",
            "scam_type": "inverted_intent",
            "language": "hi",
            "source": "advisory_pattern",
            "templates": [
                "खुशखबरी! आपके {bank} खाते में {amt} रुपये की {util} सब्सिडी वापस भेजने के लिए इस {app} अनुरोध को पिन डालकर स्वीकार करें: upi://pay?pa={vpa}&am={amt}&tn=SubsidyCredit",
                "{city} खरीदार ने {amt} रुपये भेजे हैं, खाते में क्रेडिट करने हेतु यहां पिन दबाएं: upi://pay?pa={vpa}&am={amt}&tn=ReceiveFunds",
            ],
        },
        {
            "cluster": "sealed_scam_inv_ta",
            "label": "SCAM",
            "scam_type": "inverted_intent",
            "language": "ta",
            "source": "advisory_pattern",
            "templates": [
                "நற்செய்தி! ரூ {amt} {util} மானியத் தொகை உங்கள் {bank} கணக்கிற்கு வர {app} பின் எண் உள்ளிட்டு உறுதி செய்யவும்: upi://pay?pa={vpa}&am={amt}&tn=Subsidy",
                "{city} வாங்குபவர் ரூ {amt} அனுப்பியுள்ளார், பணம் பெற பின் பதிவு செய்க: upi://pay?pa={vpa}&am={amt}&tn=Credit",
            ],
        },
        {
            "cluster": "sealed_scam_kyc_en",
            "label": "SCAM",
            "scam_type": "kyc_coercion",
            "language": "en",
            "source": "advisory_pattern",
            "templates": [
                "FINAL WARNING ({city}): {util} meter disconnection scheduled {date} for Rs {amt} pending updation. Speak to billing officer {phone} and install RustDesk.",
                "{bank} Security Desk: Netbanking frozen due to incomplete PAN compliance. Restore access before {date} at https://{bad_domain}/restore",
            ],
        },
        {
            "cluster": "sealed_scam_kyc_hinglish",
            "label": "SCAM",
            "scam_type": "kyc_coercion",
            "language": "hinglish",
            "source": "advisory_pattern",
            "templates": [
                "Dhyan de ({city}): aapka {bank} SIM aur {app} UPI {date} band hone wala hai. Turant KYC verify kare https://{shortener}/{path} pe ya {phone} pe OTP bataye.",
                "{util} meter update baki hai Rs {amt}, aaj cut hoga; {phone} pe call karke QuickSupport install kare.",
            ],
        },
        {
            "cluster": "sealed_scam_kyc_tanglish",
            "label": "SCAM",
            "scam_type": "kyc_coercion",
            "language": "tanglish",
            "source": "advisory_pattern",
            "templates": [
                "Echarikkai ({city}): unga {bank} bank card {date} freeze aagum. Udane PAN link panna {phone} ku call panni OTP sollunga.",
                "{util} current meter Rs {amt} pending, {date} disconnect pannuvom; https://{shortener}/{path} la verify pannunga.",
            ],
        },
        {
            "cluster": "sealed_scam_task_en",
            "label": "SCAM",
            "scam_type": "task_job",
            "language": "en",
            "source": "advisory_pattern",
            "templates": [
                "Hiring remote {city} online reviewers for {merchant}! Earn Rs {amt} per day rating hotels. Message mentor on Telegram & activate wallet Rs 500: upi://pay?pa={vpa}&am=500",
                "Work from home {app} promoter job: Rs {amt} daily income for simple likes. Deposit Rs 499 onboarding fee at https://{shortener}/{path}",
            ],
        },
        {
            "cluster": "sealed_scam_rew_en",
            "label": "SCAM",
            "scam_type": "reward_lottery",
            "language": "en",
            "source": "advisory_pattern",
            "templates": [
                "Spin-and-Win mega voucher worth Rs {amt} from {merchant} selected in {city}! Claim prize instantly before {date}: https://{bad_domain}/spin",
                "Congrats! Your {app} loyalty points worth Rs {amt} expire {date}; claim reward by paying Rs 99 fee: https://{shortener}/{path}",
            ],
        },
        {
            "cluster": "sealed_scam_phish_en",
            "label": "SCAM",
            "scam_type": "phishing_link",
            "language": "en",
            "source": "advisory_pattern",
            "templates": [
                "Postal department notice ({city}): {courier} item held at sorting office due to unpaid duty Rs {amt}. Confirm {bank} card before {date}: https://{shortener}/{path}",
                "{courier} warehouse alert: Unable to deliver parcel to {city}. Update address & verify Rs 25 at https://{bad_domain}/{path}",
            ],
        },
        # ── SEALED GENUINE ─────────────────────────────────────
        {
            "cluster": "sealed_gen_hn_bill",
            "label": "GENUINE",
            "scam_type": "genuine_bill",
            "language": "en",
            "source": "genuine_hard_negative",
            "is_hard_negative": True,
            "templates": [
                "upi://pay?pa={vpa}&pn={util}%20Power%20Board&am={amt}&cu=INR&tn=Consumer%20Bill",
                "{util} {city} e-Bill generated for Rs {amt}. Due date {date}. Pay anytime via BBPS inside your official {app} app.",
            ],
        },
        {
            "cluster": "sealed_gen_hn_bank",
            "label": "GENUINE",
            "scam_type": "genuine_transactional",
            "language": "en",
            "source": "genuine_hard_negative",
            "is_hard_negative": True,
            "templates": [
                "Info: INR {amt}.00 debited from {bank} A/C <ACCOUNT> toward {merchant} via {app} in {city}. Report unauthorized activity via official banking app.",
                "Refund update: {merchant} credited Rs {amt} back to your {bank} account automatically by {date}. No action or PIN needed.",
                "{bank} Compliance: Update Re-KYC in-person at {city} branch or official mobile app before {date}. Never share OTP or install screen-sharing apps.",
            ],
        },
        {
            "cluster": "sealed_gen_hn_hi",
            "label": "GENUINE",
            "scam_type": "genuine_transactional",
            "language": "hi",
            "source": "genuine_hard_negative",
            "is_hard_negative": True,
            "templates": [
                "{bank} अलर्ट ({city}): आपके खाते <ACCOUNT> में {merchant} से {amt} रुपये जमा हुए हैं। बैंक कभी भी फोन पर पिन या OTP नहीं मांगता।",
                "{util} ई-बिल: {date} तक {amt} रुपये का बिल आधिकारिक {app} से भरें।",
            ],
        },
        {
            "cluster": "sealed_gen_hn_ta",
            "label": "GENUINE",
            "scam_type": "genuine_bill",
            "language": "ta",
            "source": "genuine_hard_negative",
            "is_hard_negative": True,
            "templates": [
                "{util} ({city}): உங்கள் வீட்டு மின் கட்டணம் ரூ {amt} {date} அன்று செலுத்தப்பட்டது. ரசீது {app} கணக்கில் உள்ளது.",
                "{bank} வங்கி: {merchant} ரீஃபண்ட் ரூ {amt} கணக்கில் வரவு வைக்கப்பட்டது; OTP அல்லது பின் பகிர வேண்டாம்.",
            ],
        },
        {
            "cluster": "sealed_gen_merch_p2p",
            "label": "GENUINE",
            "scam_type": "genuine_p2p",
            "language": "en",
            "source": "genuine_hard_negative",
            "is_hard_negative": False,
            "templates": [
                "upi://pay?pa={vpa}&pn={city}MetroCard&am={amt}&cu=INR&tn=SmartCardTopup",
                "Splitting {reason} and flat share Rs {amt} via {app}: upi://pay?pa={vpa}&am={amt}&tn={reason}Share",
                "Delivered by {courier} in {city}: {merchant} {reason} order completed on {date}.",
            ],
        },
        {
            "cluster": "sealed_gen_hinglish",
            "label": "GENUINE",
            "scam_type": "genuine_p2p",
            "language": "hinglish",
            "source": "genuine_hard_negative",
            "is_hard_negative": False,
            "templates": [
                "Arre yaar {city} trip aur {reason} ka kharcha Rs {amt} split kar lete hain, shaam ko {app} pe bhej dena.",
                "{merchant} se {reason} order aa gaya {date} ko, Rs {amt} {bank} se pay kiya.",
            ],
        },
        {
            "cluster": "sealed_gen_tanglish",
            "label": "GENUINE",
            "scam_type": "genuine_p2p",
            "language": "tanglish",
            "source": "genuine_hard_negative",
            "is_hard_negative": False,
            "templates": [
                "Anna {city} {reason} bill Rs {amt} {app} pannitten, {bank} check pannunga.",
                "{merchant} {reason} share Rs {amt} indha QR la anupidu, {date} settle pannikalam.",
            ],
        },
    ]


def _render_variant(tmpl: str, rng: random.Random, sealed: bool) -> str:
    fake_vpa = (
        f"payee{rng.randint(100, 999)}@{rng.choice(['okaxis', 'ybl', 'icici', 'sbi'])}"
        if not sealed
        else f"handle{rng.randint(100, 999)}@{rng.choice(['okicici', 'paytm', 'axl'])}"
    )
    fake_phone = f"9{rng.randint(100000000, 999999999)}"
    raw = tmpl.format(
        amt=rng.choice(AMOUNTS),
        date=rng.choice(DATES),
        bank=rng.choice(BANKS),
        util=rng.choice(UTILITIES),
        courier=rng.choice(COURIERS),
        merchant=rng.choice(MERCHANTS),
        app=rng.choice(UPI_APPS),
        city=rng.choice(CITIES),
        reason=rng.choice(SPLIT_REASONS),
        otp4=f"{rng.randint(1000, 9999)}",
        path=rng.choice(SHORT_PATHS),
        bad_domain=rng.choice(BAD_DOMAINS),
        shortener=rng.choice(SHORTENERS),
        vpa=fake_vpa,
        phone=fake_phone,
    )
    return scrub_pii(raw)


def _generate_balanced_rows(
    specs: list[dict[str, Any]],
    per_cluster_cap: int,
    rng: random.Random,
    sealed: bool,
    id_prefix: str,
) -> list[dict[str, Any]]:
    rows: list[dict[str, Any]] = []
    seen_norm: set[str] = set()

    for spec in specs:
        cluster_rows: list[dict[str, Any]] = []
        attempts = 0
        while len(cluster_rows) < per_cluster_cap and attempts < per_cluster_cap * 15:
            attempts += 1
            tmpl = rng.choice(spec["templates"])
            text = _render_variant(tmpl, rng, sealed=sealed)
            if spec["label"] == "SCAM":
                text = _apply_obfuscation(text, rng, prob=0.22)
            assert not has_unscrubbed_pii(text), f"Unscrubbed PII leaked in generated text: {text}"
            norm = normalize_text(text)
            if norm in seen_norm:
                continue
            seen_norm.add(norm)
            cluster_rows.append(
                {
                    "id": f"{id_prefix}_{spec['cluster']}_{len(cluster_rows):04d}",
                    "text": text,
                    "label": spec["label"],
                    "scam_type": spec["scam_type"],
                    "language": spec["language"],
                    "source": spec["source"],
                    "template_cluster_id": spec["cluster"],
                    "is_hard_negative": bool(spec.get("is_hard_negative", False)),
                }
            )
        rows.extend(cluster_rows)

    rng.shuffle(rows)
    return rows


def _group_train_val(rows: list[dict[str, Any]], rng: random.Random) -> tuple[list[dict[str, Any]], list[dict[str, Any]]]:
    by_cluster: dict[str, list[dict[str, Any]]] = {}
    for row in rows:
        by_cluster.setdefault(row["template_cluster_id"], []).append(row)

    # Pick stratified validation clusters across (label, non-en vs en) for ~70/15/15 split.
    val_clusters = {
        "scam_inv_en_2",
        "scam_kyc_ta_1",
        "scam_task_hinglish_1",
        "gen_hn_otp_en_1",
        "gen_hn_ta_1",
        "gen_deliv_en_1",
    }

    train_rows: list[dict[str, Any]] = []
    val_rows: list[dict[str, Any]] = []
    for c, cluster_rows in by_cluster.items():
        if c in val_clusters:
            val_rows.extend(cluster_rows)
        else:
            train_rows.extend(cluster_rows)

    rng.shuffle(train_rows)
    rng.shuffle(val_rows)
    return train_rows, val_rows


def _write_jsonl(path: Path, rows: list[dict[str, Any]]) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text("\n".join(json.dumps(r, ensure_ascii=False) for r in rows) + "\n", encoding="utf-8")


def main() -> None:
    parser = argparse.ArgumentParser(description="Generate leak-free RefGuard ML dataset splits.")
    parser.add_argument("--out-dir", type=Path, default=Path(__file__).resolve().parents[1] / "data")
    parser.add_argument("--merge-real", type=Path, default=None, help="Optional scrubbed real_consent JSONL")
    args = parser.parse_args()

    rng = random.Random(SEED)
    # 30 clusters in train_val (~115-150 each -> balanced across scams/genuines & languages)
    tv_specs = _train_val_specs()
    scam_tv = _generate_balanced_rows(
        [s for s in tv_specs if s["label"] == "SCAM"], per_cluster_cap=110, rng=rng, sealed=False, id_prefix="tv"
    )
    gen_tv = _generate_balanced_rows(
        [s for s in tv_specs if s["label"] == "GENUINE"], per_cluster_cap=165, rng=rng, sealed=False, id_prefix="tv"
    )
    train_rows, val_rows = _group_train_val(scam_tv + gen_tv, rng=rng)

    sealed_specs = _sealed_test_specs()
    scam_sealed = _generate_balanced_rows(
        [s for s in sealed_specs if s["label"] == "SCAM"], per_cluster_cap=45, rng=rng, sealed=True, id_prefix="sealed"
    )
    gen_sealed = _generate_balanced_rows(
        [s for s in sealed_specs if s["label"] == "GENUINE"], per_cluster_cap=58, rng=rng, sealed=True, id_prefix="sealed"
    )
    sealed_rows = scam_sealed + gen_sealed
    rng.shuffle(sealed_rows)

    if args.merge_real and args.merge_real.exists():
        real_rows = [
            json.loads(line)
            for line in args.merge_real.read_text(encoding="utf-8").splitlines()
            if line.strip()
        ]
        for idx, r in enumerate(real_rows):
            r["text"] = scrub_pii(r["text"])
            r.setdefault("source", "real_consent")
            r.setdefault("template_cluster_id", f"real_{hashlib.md5(r['text'].encode()).hexdigest()[:8]}")
            if idx % 5 == 0:
                sealed_rows.append(r)
            else:
                train_rows.append(r)

    scams_200 = [r for r in val_rows if r["label"] == "SCAM"][:100]
    gens_200 = [r for r in val_rows if r["label"] == "GENUINE"][:100]
    baseline_200 = scams_200 + gens_200
    random.Random(SEED + 99).shuffle(baseline_200)

    _write_jsonl(args.out_dir / "train.jsonl", train_rows)
    _write_jsonl(args.out_dir / "val.jsonl", val_rows)
    _write_jsonl(args.out_dir / "test_sealed.jsonl", sealed_rows)
    _write_jsonl(args.out_dir / "baseline_200.jsonl", baseline_200)

    print(
        f"Dataset built: train={len(train_rows)}, val={len(val_rows)}, "
        f"test_sealed={len(sealed_rows)}, baseline_200={len(baseline_200)}"
    )


if __name__ == "__main__":
    main()
