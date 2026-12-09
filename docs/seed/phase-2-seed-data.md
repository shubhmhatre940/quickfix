# Phase 2 Seed Data Specification (Founder-Provided, Binding Defaults)

> All values below are **binding Phase 2 defaults** seeded for `local` and `test` profiles via `database/seed/R__phase2_seed_data.sql` and editable later from the Admin Dashboard. Nothing commercial may be hardcoded in application code.

## Rules

- **Currency**: All monetary amounts are stored as **integer paise** (`Rs 199 = 19900`, `Rs 249 = 24900`, `Rs 299 = 29900`, `Rs 349 = 34900`).
- **Localisation**: Every category, sub-service, and issue type carries English (`en`), Hindi (`hi`), and Marathi (`mr`) labels.
- **Translation Review Status**: Every localised label has `translation_review_status` (`NEEDS_REVIEW` or `REVIEWED`). All seeded **Hindi (`hi`) and Marathi (`mr`)** labels are seeded as **`NEEDS_REVIEW`** because a native speaker has not verified them yet. The Admin Dashboard shows a `NEEDS REVIEW` badge; `NEEDS_REVIEW` labels remain usable in the bot menu.
- **Placeholder Fees (`TEST MODE`)**: Visiting fee amounts below are **placeholders for testing** and marked `PLACEHOLDER / TEST MODE` in the Admin Dashboard.
- **Pilot Service Area**: **Azad Nagar, Andheri West, Mumbai — PIN `400053`**, time zone **`Asia/Kolkata`**.

---

## Service Categories

| slug | English (`en`, `REVIEWED`) | Hindi (`hi`, `NEEDS_REVIEW`) | Marathi (`mr`, `NEEDS_REVIEW`) |
| --- | --- | --- | --- |
| `electrician` | Electrician | इलेक्ट्रीशियन | इलेक्ट्रिशियन |
| `plumber` | Plumber | प्लंबर | प्लंबर |
| `carpenter` | Carpenter | कारपेंटर | सुतार (कारपेंटर) |

---

## Sub-Services (Visiting Fee per Sub-Service — Placeholder Test Amounts)

### Electrician (`electrician`)

| slug | English | Hindi | Marathi | Visit Fee (Rs / Paise) |
| --- | --- | --- | --- | --- |
| `elec-fan` | Fan repair and installation | पंखा रिपेयर और इंस्टॉलेशन | पंखा दुरुस्ती आणि बसवणे | Rs 199 (`19900`) |
| `elec-switch` | Switch and socket | स्विच और सॉकेट | स्विच आणि सॉकेट | Rs 199 (`19900`) |
| `elec-light` | Lights and fittings | लाइट और फिटिंग | लाईट आणि फिटिंग | Rs 199 (`19900`) |
| `elec-wiring` | Wiring, MCB and power problems | वायरिंग, MCB और बिजली की समस्या | वायरिंग, MCB आणि वीज समस्या | Rs 249 (`24900`) |
| `elec-geyser` | Geyser and appliance electrical work | गीजर और उपकरण (बिजली संबंधी) | गिझर आणि उपकरणे (विजेशी संबंधित) | Rs 249 (`24900`) |

### Plumber (`plumber`)

| slug | English | Hindi | Marathi | Visit Fee (Rs / Paise) |
| --- | --- | --- | --- | --- |
| `plum-tap` | Tap and mixer | नल और मिक्सर | नळ आणि मिक्सर | Rs 249 (`24900`) |
| `plum-leak` | Water leakage | पानी का रिसाव | पाणी गळती | Rs 299 (`29900`) |
| `plum-drain` | Drain and blockage | नाली और ब्लॉकेज | निचरा आणि तुंबणे | Rs 299 (`29900`) |
| `plum-bath` | Toilet and bathroom fittings | टॉयलेट और बाथरूम फिटिंग | टॉयलेट आणि बाथरूम फिटिंग | Rs 249 (`24900`) |
| `plum-tank` | Water tank, motor and pump | पानी की टंकी और मोटर/पंप | पाण्याची टाकी आणि मोटर/पंप | Rs 249 (`24900`) |

### Carpenter (`carpenter`)

| slug | English | Hindi | Marathi | Visit Fee (Rs / Paise) |
| --- | --- | --- | --- | --- |
| `carp-door` | Door and lock | दरवाज़ा और ताला | दरवाजा आणि कुलूप | Rs 299 (`29900`) |
| `carp-furniture` | Furniture repair | फर्नीचर रिपेयर | फर्निचर दुरुस्ती | Rs 299 (`29900`) |
| `carp-wardrobe` | Wardrobe and drawers | अलमारी और दराज | कपाट आणि ड्रॉवर | Rs 299 (`29900`) |
| `carp-assembly` | Assembly and installation | असेंबली और इंस्टॉलेशन | जोडणी आणि बसवणे | Rs 299 (`29900`) |
| `carp-polish` | Polish and minor carpentry | पॉलिश और छोटा कारपेंटरी काम | पॉलिश आणि लहान सुतारकाम | Rs 349 (`34900`) |

---

## Issue Types (48 Total)

### `elec-fan`
| English | Hindi | Marathi |
| --- | --- | --- |
| Fan not working | पंखा नहीं चल रहा | पंखा चालत नाही |
| Fan making noise | पंखे से आवाज़ आ रही है | पंख्याचा आवाज येत आहे |
| Fan speed is slow | पंखे की स्पीड कम है | पंख्याचा वेग कमी आहे |
| New fan installation | नया पंखा लगवाना है | नवीन पंखा बसवायचा आहे |

### `elec-switch`
| English | Hindi | Marathi |
| --- | --- | --- |
| Switch broken or sparking | स्विच टूटा है या चिंगारी निकल रही है | स्विच तुटला आहे किंवा ठिणग्या येत आहेत |
| Socket not working | सॉकेट काम नहीं कर रहा | सॉकेट चालत नाही |
| Replace switch board | स्विच बोर्ड बदलना है | स्विच बोर्ड बदलायचा आहे |

### `elec-light`
| English | Hindi | Marathi |
| --- | --- | --- |
| Light not working | लाइट नहीं जल रही | लाईट लागत नाही |
| Replace tube, LED or holder | ट्यूब, एलईडी या होल्डर बदलना है | ट्यूब, एलईडी किंवा होल्डर बदलायचा आहे |
| Install new light or chandelier | नई लाइट या झूमर लगवाना है | नवीन लाईट किंवा झुंबर बसवायचे आहे |

### `elec-wiring`
| English | Hindi | Marathi |
| --- | --- | --- |
| Power keeps tripping | बिजली बार-बार ट्रिप हो रही है | वीज वारंवार ट्रिप होत आहे |
| Short circuit or burning smell | शॉर्ट सर्किट या जलने की बदबू | शॉर्ट सर्किट किंवा जळाल्याचा वास |
| No power in part of the house | घर के कुछ हिस्से में बिजली नहीं है | घरातील काही भागात वीज नाही |
| New point or wiring work | नया पॉइंट या वायरिंग का काम | नवीन पॉइंट किंवा वायरिंगचे काम |

### `elec-geyser`
| English | Hindi | Marathi |
| --- | --- | --- |
| Geyser not heating | गीजर गरम नहीं कर रहा | गिझर गरम होत नाही |
| Install geyser | गीजर लगवाना है | गिझर बसवायचा आहे |
| Doorbell or inverter problem | डोरबेल या इन्वर्टर की समस्या | डोअरबेल किंवा इन्व्हर्टर समस्या |
| Earthing check | अर्थिंग की जांच | अर्थिंग तपासणी |

### `plum-tap`
| English | Hindi | Marathi |
| --- | --- | --- |
| Tap is leaking | नल से पानी टपक रहा है | नळ गळत आहे |
| Replace tap or mixer | नल या मिक्सर बदलना है | नळ किंवा मिक्सर बदलायचा आहे |
| Low water flow from tap | नल में पानी कम आ रहा है | नळाला पाणी कमी येते |

### `plum-leak`
| English | Hindi | Marathi |
| --- | --- | --- |
| Pipe leakage | पाइप से पानी लीक हो रहा है | पाईपमधून पाणी गळत आहे |
| Wall dampness or seepage | दीवार में सीलन या रिसाव | भिंतीत ओलावा किंवा पाझर |
| Ceiling leakage | छत से पानी टपक रहा है | छतातून पाणी गळत आहे |

### `plum-drain`
| English | Hindi | Marathi |
| --- | --- | --- |
| Kitchen sink blocked | किचन सिंक जाम है | किचन सिंक तुंबले आहे |
| Toilet or commode blocked | टॉयलेट या कमोड जाम है | टॉयलेट किंवा कमोड तुंबले आहे |
| Bathroom drain is slow | बाथरूम की नाली धीमी है | बाथरूमचा निचरा हळू आहे |

### `plum-bath`
| English | Hindi | Marathi |
| --- | --- | --- |
| Flush tank problem | फ्लश टैंक की समस्या | फ्लश टँक समस्या |
| Fix shower or health faucet | शॉवर या हेल्थ फॉसेट ठीक करना है | शॉवर किंवा हेल्थ फॉसेट दुरुस्त करायचा आहे |
| Install commode or wash basin | कमोड या वॉश बेसिन लगवाना है | कमोड किंवा वॉश बेसिन बसवायचे आहे |

### `plum-tank`
| English | Hindi | Marathi |
| --- | --- | --- |
| Water motor not working | पानी की मोटर नहीं चल रही | पाण्याची मोटर चालत नाही |
| Tank overflow or float valve issue | टंकी ओवरफ्लो या फ्लोट वाल्व की समस्या | टाकी ओव्हरफ्लो किंवा फ्लोट व्हॉल्व्ह समस्या |
| Low water pressure | पानी का प्रेशर कम है | पाण्याचा दाब कमी आहे |

### `carp-door`
| English | Hindi | Marathi |
| --- | --- | --- |
| Door does not close properly | दरवाज़ा ठीक से बंद नहीं होता | दरवाजा नीट बंद होत नाही |
| Repair or replace lock or latch | ताला या कुंडी ठीक करना या बदलना है | कुलूप किंवा कडी दुरुस्त करायची किंवा बदलायची आहे |
| Replace hinge or handle | कब्ज़ा या हैंडल बदलना है | बिजागरी किंवा हँडल बदलायचे आहे |

### `carp-furniture`
| English | Hindi | Marathi |
| --- | --- | --- |
| Bed or cot repair | पलंग की मरम्मत | पलंग दुरुस्ती |
| Table or chair repair | टेबल या कुर्सी की मरम्मत | टेबल किंवा खुर्ची दुरुस्ती |
| Sofa wooden frame repair | सोफे के लकड़ी के ढाँचे की मरम्मत | सोफ्याच्या लाकडी चौकटीची दुरुस्ती |

### `carp-wardrobe`
| English | Hindi | Marathi |
| --- | --- | --- |
| Drawer stuck or broken | दराज अटकी या टूटी है | ड्रॉवर अडकला किंवा तुटला आहे |
| Wardrobe door or channel fix | अलमारी का दरवाज़ा या चैनल ठीक करना है | कपाटाचा दरवाजा किंवा चॅनेल दुरुस्त करायचा आहे |
| Shelf installation | शेल्फ लगवाना है | शेल्फ बसवायचे आहे |

### `carp-assembly`
| English | Hindi | Marathi |
| --- | --- | --- |
| Assemble flat-pack furniture | फ्लैट-पैक फर्नीचर जोड़ना है | फ्लॅट-पॅक फर्निचर जोडायचे आहे |
| Curtain rod or wall hanging | पर्दे की रॉड या दीवार पर सामान लगाना है | पडद्याची रॉड किंवा भिंतीवर वस्तू लावायच्या आहेत |
| TV unit or wall mount | टीवी यूनिट या वॉल माउंट | टीव्ही युनिट किंवा वॉल माउंट |

### `carp-polish`
| English | Hindi | Marathi |
| --- | --- | --- |
| Polish or scratch repair | पॉलिश या खरोंच की मरम्मत | पॉलिश किंवा ओरखडे दुरुस्ती |
| Window frame repair | खिड़की के फ्रेम की मरम्मत | खिडकीच्या चौकटीची दुरुस्ती |
| Small custom work (quote on visit) | छोटा कस्टम काम (विज़िट पर कोटेशन) | लहान कस्टम काम (भेटीत कोटेशन) |

---

## Commercial & Operational Defaults

- **Commission Settings**:
  - Global default: **`12%`** (`1200` bps). Allowed range: **`5%` (`500` bps) to `25%` (`2500` bps)**. Reject out-of-range values with clear validation error. Zero category/service/technician overrides at launch.
  - Commission base: approved labour only. Materials excluded.
  - Visiting fee is **not commissionable** (`include_visit_fee_in_commission_base = false` for all services; admin toggle kept).
  - Repeat-booking rate: `NULL` (defaults to global rate).
- **Visit Fee Rules**:
  - Shown before booking confirmation, paid directly to technician, `visit_fee_adjustable_in_quote = true` for all seeded services.
- **Cancellation & No-Show Policies** (all fees **DISABLED** by default; recorded only, never auto-charged):
  - `CUSTOMER_CANCELLATION`: free before acceptance and before en route; en-route late fee disabled (`late_fee_bps_of_visit_fee = 5000` suggested when enabled later), stored as `RECORDED_MANUAL`.
  - `CUSTOMER_NO_SHOW`: fee disabled (`late_fee_bps_of_visit_fee = 10000` suggested when enabled later), `no_show_wait_minutes = 15`, stored as `RECORDED_MANUAL`.
  - `TECHNICIAN_CANCELLATION`: no charge to customer, triggers reassignment, counts against reliability (`3` cancellations in `7` days opens admin review).
  - `TECHNICIAN_NO_SHOW`: no charge to customer, immediate reassignment, recorded for admin review, `no_show_wait_minutes = 15`.
- **Dispatch Settings**:
  - Waves: `0–1 km`, `1–2 km`, `2–3 km`; maximum radius `5 km`; offer window `15 seconds`; batch size `3 technicians per wave`; operating hours `09:00`–`21:00` `Asia/Kolkata`.
- **Warranty Policy (Placeholder)**:
  - Workmanship warranty `7 days` for completed jobs, claim window `7 days`. Marked `PLACEHOLDER / TEST MODE` pending lawyer review (`GB-03`).
- **Weekly Remittance Policy (Placeholder)**:
  - Cut-off `SUNDAY`, statement `MONDAY`, due `WEDNESDAY`, grace period `3 days`, admin review required before pausing offers, disputed balances excluded from pause. Marked `PLACEHOLDER / TEST MODE` pending official company bank/UPI (`GB-01`).
