export type Locale = 'en' | 'hi' | 'mr';

export interface TranslationDictionary {
  appTitle: string;
  portalSubtitle: string;
  signOut: string;
  languageLabel: string;
  navDashboard: string;
  navProfile: string;
  navLocation: string;
  navOffers: string;
  navEarnings: string;
  navSupport: string;
  loginHeading: string;
  loginHelp: string;
  phoneLabel: string;
  passwordLabel: string;
  phoneValidationError: string;
  signIn: string;
  signingIn: string;
  signInFailed: string;
  bannerLocationOn: string;
  bannerReconnecting: string;
  bannerStaleWarning: string;
  bannerDegradedWarning: string;
  lastUpdated: string;
  accuracyMeters: string;
  neverUpdated: string;
  goOfflineNow: string;
  dashboardHeading: string;
  availabilityHeading: string;
  presenceStatusLabel: string;
  locationStateLabel: string;
  sessionExpiresAt: string;
  renewSession: string;
  goOnline: string;
  goOffline: string;
  pauseAvailability: string;
  resumeAvailability: string;
  consentTitle: string;
  consentBody: string;
  consentLimitation: string;
  consentActionStart: string;
  notEligibleTitle: string;
  profileCompletion: string;
  summaryActiveJobTitle: string;
  summaryPendingOffersTitle: string;
  summaryWeeklyDuesTitle: string;
  placeholderNotice: string;
  testModeNotice: string;
  profileHeading: string;
  displayNameLabel: string;
  experienceYearsLabel: string;
  bioLabel: string;
  preferredLanguageLabel: string;
  spokenLanguagesLabel: string;
  emergencyNameLabel: string;
  emergencyPhoneLabel: string;
  skillsHeading: string;
  serviceAreasHeading: string;
  verifiedBadge: string;
  pendingBadge: string;
  saveProfile: string;
  savingProfile: string;
  profileSaved: string;
  termsHeading: string;
  termsPlaceholderBadge: string;
  termsBody: string;
  termsAcceptedAt: string;
  acceptTermsButton: string;
  documentsHeading: string;
  documentsTestModeHint: string;
  documentTypeLabel: string;
  documentFileLabel: string;
  uploadDocumentButton: string;
  uploadingDocument: string;
  noDocumentsYet: string;
  locationHeading: string;
  locationWhyHeading: string;
  locationModeHeading: string;
  modeWaiting: string;
  modeEnRoute: string;
  telemetryHeading: string;
  retryQueueNotice: string;
  throttledNotice: string;
  errGeolocationUnsupported: string;
  errPermissionDenied: string;
  errGpsUnavailable: string;
  errGpsTimeout: string;
  errPoorAccuracy: string;
  errNetworkRetry: string;
  errOnlineFailed: string;
  offersHeading: string;
  offersPlaceholderBody: string;
  earningsHeading: string;
  earningsPlaceholderBody: string;
  supportHeading: string;
  supportCategoryLabel: string;
  supportDescriptionLabel: string;
  supportSubmitButton: string;
  supportSubmitted: string;
  supportHistoryHeading: string;
  noSupportTickets: string;
  loadingLabel: string;
  refreshLabel: string;
}

export const TRANSLATIONS: Record<Locale, TranslationDictionary> = {
  en: {
    appTitle: 'Technician Portal',
    portalSubtitle: 'Availability, Profile & Live Location',
    signOut: 'Sign Out',
    languageLabel: 'Language',
    navDashboard: 'Dashboard',
    navProfile: 'Profile',
    navLocation: 'Location',
    navOffers: 'Offers & Jobs',
    navEarnings: 'Earnings',
    navSupport: 'Support',
    loginHeading: 'QuickFix Technician Portal',
    loginHelp:
      'Sign in with your registered phone number. Only approved and active technicians can go online.',
    phoneLabel: 'Registered Phone (E.164)',
    passwordLabel: 'Password',
    phoneValidationError:
      'Enter your registered phone number in E.164 format (e.g. +919000000001).',
    signIn: 'Sign In',
    signingIn: 'Signing in…',
    signInFailed: 'Unable to sign in. Please try again.',
    bannerLocationOn: 'LOCATION SHARING ON',
    bannerReconnecting: 'NETWORK OFFLINE — RETRYING LOCATION (NOT LIVE)',
    bannerStaleWarning: 'LOCATION STALE — UPDATE REQUIRED',
    bannerDegradedWarning: 'LOCATION SHARING ON — LOW GPS ACCURACY',
    lastUpdated: 'Last update',
    accuracyMeters: 'Accuracy',
    neverUpdated: 'Waiting for fix…',
    goOfflineNow: 'GO OFFLINE',
    dashboardHeading: 'Technician Dashboard',
    availabilityHeading: 'Availability & Live Location',
    presenceStatusLabel: 'Presence status',
    locationStateLabel: 'Location state',
    sessionExpiresAt: 'Online session expires',
    renewSession: 'Renew Session',
    goOnline: 'GO ONLINE',
    goOffline: 'GO OFFLINE',
    pauseAvailability: 'Pause',
    resumeAvailability: 'Resume',
    consentTitle: 'Before you go online',
    consentBody:
      'QuickFix uses your live browser location while you are online to match nearby jobs in Azad Nagar / Andheri West and verify arrival. Location sharing stops immediately when you tap GO OFFLINE.',
    consentLimitation:
      'Browser limitation: Keep this portal open while online. Background GPS tracking is not guaranteed when the screen is locked or browser is closed.',
    consentActionStart: 'Allow Location & GO ONLINE',
    notEligibleTitle: 'Online availability locked until requirements are complete:',
    profileCompletion: 'Profile completion',
    summaryActiveJobTitle: 'Active Job',
    summaryPendingOffersTitle: 'Pending Offers',
    summaryWeeklyDuesTitle: 'Weekly Commission Due',
    placeholderNotice: 'PLACEHOLDER — This workflow unlocks in upcoming phases.',
    testModeNotice: 'TEST MODE / PLACEHOLDER — No real money or real customer data.',
    profileHeading: 'Profile, Skills & Verification',
    displayNameLabel: 'Display Name',
    experienceYearsLabel: 'Experience (years)',
    bioLabel: 'Short Bio',
    preferredLanguageLabel: 'Preferred Portal Language',
    spokenLanguagesLabel: 'Spoken Languages (comma-separated, e.g. en,hi,mr)',
    emergencyNameLabel: 'Emergency Contact Name',
    emergencyPhoneLabel: 'Emergency Contact Phone',
    skillsHeading: 'Service Skills',
    serviceAreasHeading: 'Service Areas',
    verifiedBadge: 'Verified',
    pendingBadge: 'Pending verification',
    saveProfile: 'Save Profile & Skills',
    savingProfile: 'Saving…',
    profileSaved: 'Profile saved successfully.',
    termsHeading: 'Technician Agreement & Consent',
    termsPlaceholderBadge: 'PLACEHOLDER — NOT LEGAL ADVICE (TEST MODE)',
    termsBody:
      'I agree to QuickFix pilot onboarding terms, portal-only live GPS sharing while online, truthful job/payment reporting, and safety standards.',
    termsAcceptedAt: 'Accepted current agreement',
    acceptTermsButton: 'Accept Agreement',
    documentsHeading: 'Verification Documents (Private Storage)',
    documentsTestModeHint:
      'TEST MODE: Upload synthetic test JPEG, PNG, WEBP, or PDF files only (max 5 MB). Do NOT upload real Aadhaar/PAN documents.',
    documentTypeLabel: 'Document Type',
    documentFileLabel: 'Select File',
    uploadDocumentButton: 'Upload Document',
    uploadingDocument: 'Uploading…',
    noDocumentsYet: 'No verification documents uploaded yet.',
    locationHeading: 'Live Location Sharing',
    locationWhyHeading: 'Why QuickFix asks for location',
    locationModeHeading: 'Update Interval Mode',
    modeWaiting: 'Waiting for jobs',
    modeEnRoute: 'En route to customer',
    telemetryHeading: 'Live GPS Telemetry',
    retryQueueNotice: 'Pending location retry queued until network recovers.',
    throttledNotice: 'Duplicate or tiny-movement GPS update was throttled to save battery.',
    errGeolocationUnsupported: 'This browser does not support Geolocation.',
    errPermissionDenied:
      'Location permission was denied. Enable browser location permission for this site to go online.',
    errGpsUnavailable:
      'GPS / Location Services appear turned off or unavailable. Turn on device GPS and retry.',
    errGpsTimeout: 'Timed out waiting for a GPS lock. Move near a window or open area and retry.',
    errPoorAccuracy:
      'GPS accuracy is currently weak. Live dispatch may pause until signal improves.',
    errNetworkRetry:
      'Network lost while sending location. You are NOT shown as LIVE until updates resume.',
    errOnlineFailed: 'Unable to go online. Verify your approval status, terms, and GPS signal.',
    offersHeading: 'Job Offers & Active Jobs',
    offersPlaceholderBody:
      'PLACEHOLDER (Phases 5–6): Nearby WhatsApp customer bookings, 15-second offer acceptance, arrival OTP, and quote approvals will appear here.',
    earningsHeading: 'Earnings & Weekly Commission Dues',
    earningsPlaceholderBody:
      'TEST MODE / PLACEHOLDER (Phase 7): Approved labour totals, 12% commission summary, Sunday cut-off statements, and manual UPI UTR remittance tracking will appear here. Company bank/UPI details are not yet active.',
    supportHeading: 'Technician Support & Incident Report',
    supportCategoryLabel: 'Issue Category',
    supportDescriptionLabel: 'Describe the issue',
    supportSubmitButton: 'Submit Support Request',
    supportSubmitted: 'Support ticket submitted.',
    supportHistoryHeading: 'Recent Support Tickets',
    noSupportTickets: 'No support tickets submitted yet.',
    loadingLabel: 'Loading…',
    refreshLabel: 'Refresh',
  },
  hi: {
    appTitle: 'टेक्नीशियन पोर्टल',
    portalSubtitle: 'उपलब्धता, प्रोफ़ाइल और लाइव लोकेशन',
    signOut: 'लॉग आउट',
    languageLabel: 'भाषा',
    navDashboard: 'डैशबोर्ड',
    navProfile: 'प्रोफ़ाइल',
    navLocation: 'लोकेशन',
    navOffers: 'ऑफ़र और काम',
    navEarnings: 'कमाई',
    navSupport: 'सहायता',
    loginHeading: 'QuickFix टेक्नीशियन पोर्टल',
    loginHelp: 'अपने पंजीकृत फ़ोन नंबर से लॉग इन करें। केवल स्वीकृत और सक्रिय टेक्नीशियन ही ऑनलाइन जा सकते हैं।',
    phoneLabel: 'पंजीकृत फ़ोन नंबर (E.164)',
    passwordLabel: 'पासवर्ड',
    phoneValidationError: 'अपना पंजीकृत फ़ोन नंबर E.164 फ़ॉर्मेट में दर्ज करें (जैसे +919000000001)।',
    signIn: 'लॉग इन करें',
    signingIn: 'लॉग इन हो रहा है…',
    signInFailed: 'लॉग इन नहीं हो सका। कृपया पुनः प्रयास करें।',
    bannerLocationOn: 'लोकेशन शेयरिंग चालू है (LOCATION SHARING ON)',
    bannerReconnecting: 'नेटवर्क बंद — लोकेशन पुनः भेज रहे हैं (लाइव नहीं)',
    bannerStaleWarning: 'लोकेशन पुरानी हो गई है — अपडेट आवश्यक है',
    bannerDegradedWarning: 'लोकेशन चालू है — जीपीएस सिग्नल कमजोर है',
    lastUpdated: 'अंतिम अपडेट',
    accuracyMeters: 'सटीकता',
    neverUpdated: 'जीपीएस सिग्नल की प्रतीक्षा…',
    goOfflineNow: 'ऑफ़लाइन हों',
    dashboardHeading: 'टेक्नीशियन डैशबोर्ड',
    availabilityHeading: 'उपलब्धता और लाइव लोकेशन',
    presenceStatusLabel: 'उपस्थिति स्थिति',
    locationStateLabel: 'लोकेशन स्थिति',
    sessionExpiresAt: 'ऑनलाइन सत्र समाप्त होगा',
    renewSession: 'सत्र बढ़ाएँ',
    goOnline: 'ऑनलाइन जाएँ (GO ONLINE)',
    goOffline: 'ऑफ़लाइन हों (GO OFFLINE)',
    pauseAvailability: 'विराम लें',
    resumeAvailability: 'फिर शुरू करें',
    consentTitle: 'ऑनलाइन जाने से पहले',
    consentBody:
      'आज़ाद नगर / अंधेरी वेस्ट में नज़दीकी काम देने के लिए QuickFix केवल ऑनलाइन रहते समय आपकी ब्राउज़र लोकेशन उपयोग करता है। ऑफ़लाइन होते ही लोकेशन शेयरिंग तुरंत बंद हो जाती है।',
    consentLimitation:
      'ब्राउज़र सीमा: ऑनलाइन रहते हुए यह पोर्टल खुला रखें। स्क्रीन लॉक या ब्राउज़र बंद होने पर बैकग्राउंड ट्रैकिंग की गारंटी नहीं है।',
    consentActionStart: 'लोकेशन अनुमति दें और ऑनलाइन जाएँ',
    notEligibleTitle: 'ऑनलाइन जाने से पहले ये चरण पूरे करें:',
    profileCompletion: 'प्रोफ़ाइल पूर्णता',
    summaryActiveJobTitle: 'चालू काम',
    summaryPendingOffersTitle: 'लंबित ऑफ़र',
    summaryWeeklyDuesTitle: 'साप्ताहिक कमीशन बकाया',
    placeholderNotice: 'प्लेसहोल्डर — यह सुविधा अगले चरण में उपलब्ध होगी।',
    testModeNotice: 'TEST MODE / PLACEHOLDER — कोई वास्तविक पैसा या ग्राहक डेटा नहीं।',
    profileHeading: 'प्रोफ़ाइल, कौशल और सत्यापन',
    displayNameLabel: 'नाम',
    experienceYearsLabel: 'अनुभव (वर्ष)',
    bioLabel: 'संक्षिप्त परिचय',
    preferredLanguageLabel: 'पसंदीदा भाषा',
    spokenLanguagesLabel: 'बोली जाने वाली भाषाएँ (जैसे en,hi,mr)',
    emergencyNameLabel: 'आपातकालीन संपर्क नाम',
    emergencyPhoneLabel: 'आपातकालीन फ़ोन नंबर',
    skillsHeading: 'सेवा कौशल',
    serviceAreasHeading: 'सेवा क्षेत्र',
    verifiedBadge: 'सत्यापित',
    pendingBadge: 'सत्यापन लंबित',
    saveProfile: 'प्रोफ़ाइल सेव करें',
    savingProfile: 'सेव हो रहा है…',
    profileSaved: 'प्रोफ़ाइल सफलतापूर्वक सेव हो गई।',
    termsHeading: 'टेक्नीशियन नियम और सहमति',
    termsPlaceholderBadge: 'प्लेसहोल्डर — कानूनी सलाह नहीं (TEST MODE)',
    termsBody:
      'मैं QuickFix पायलट शर्तों, ऑनलाइन रहते समय पोर्टल लोकेशन शेयरिंग, सही कार्य/भुगतान रिपोर्टिंग और सुरक्षा नियमों से सहमत हूँ।',
    termsAcceptedAt: 'वर्तमान समझौता स्वीकृत',
    acceptTermsButton: 'नियम स्वीकार करें',
    documentsHeading: 'सत्यापन दस्तावेज़ (निजी स्टोरेज)',
    documentsTestModeHint:
      'TEST MODE: केवल टेस्ट JPEG, PNG, WEBP या PDF अपलोड करें (अधिकतम 5 MB)। असली आधार/पैन अपलोड न करें।',
    documentTypeLabel: 'दस्तावेज़ का प्रकार',
    documentFileLabel: 'फ़ाइल चुनें',
    uploadDocumentButton: 'दस्तावेज़ अपलोड करें',
    uploadingDocument: 'अपलोड हो रहा है…',
    noDocumentsYet: 'अभी कोई दस्तावेज़ अपलोड नहीं हुआ है।',
    locationHeading: 'लाइव लोकेशन शेयरिंग',
    locationWhyHeading: 'QuickFix लोकेशन क्यों माँगता है',
    locationModeHeading: 'अपडेट अंतराल मोड',
    modeWaiting: 'काम की प्रतीक्षा में',
    modeEnRoute: 'ग्राहक के रास्ते में',
    telemetryHeading: 'लाइव जीपीएस जानकारी',
    retryQueueNotice: 'नेटवर्क वापस आने पर लोकेशन फिर से भेजी जाएगी।',
    throttledNotice: 'बैटरी बचाने के लिए बहुत छोटे बदलाव को रोका गया।',
    errGeolocationUnsupported: 'यह ब्राउज़र लोकेशन सेवा का समर्थन नहीं करता।',
    errPermissionDenied: 'लोकेशन अनुमति अस्वीकार की गई। ऑनलाइन जाने के लिए अनुमति चालू करें।',
    errGpsUnavailable: 'जीपीएस बंद या अनुपलब्ध है। कृपया फ़ोन का जीपीएस चालू करें।',
    errGpsTimeout: 'जीपीएस सिग्नल मिलने में समय समाप्त हो गया। खुली जगह पर पुनः प्रयास करें।',
    errPoorAccuracy: 'जीपीएस सटीकता अभी कमजोर है। बेहतर सिग्नल का इंतज़ार करें।',
    errNetworkRetry: 'नेटवर्क बंद हो गया है। अपडेट फिर शुरू होने तक लाइव स्थिति नहीं दिखेगी।',
    errOnlineFailed: 'ऑनलाइन नहीं जा सके। स्वीकृति, शर्तें और जीपीएस जाँचें।',
    offersHeading: 'जॉब ऑफ़र और चालू काम',
    offersPlaceholderBody:
      'प्लेसहोल्डर (चरण 5–6): नज़दीकी बुकिंग ऑफ़र, 15 सेकंड स्वीकृति, अराइवल OTP और कोटेशन यहाँ दिखेंगे।',
    earningsHeading: 'कमाई और साप्ताहिक कमीशन बकाया',
    earningsPlaceholderBody:
      'TEST MODE / PLACEHOLDER (चरण 7): श्रम कमाई, 12% कमीशन विवरण और UPI UTR रसीद यहाँ दिखेगी।',
    supportHeading: 'टेक्नीशियन सहायता',
    supportCategoryLabel: 'समस्या श्रेणी',
    supportDescriptionLabel: 'समस्या का विवरण लिखें',
    supportSubmitButton: 'सहायता अनुरोध भेजें',
    supportSubmitted: 'सहायता टिकट दर्ज हो गया है।',
    supportHistoryHeading: 'हाल के सहायता टिकट',
    noSupportTickets: 'अभी कोई सहायता टिकट नहीं है।',
    loadingLabel: 'लोड हो रहा है…',
    refreshLabel: 'रीफ़्रेश करें',
  },
  mr: {
    appTitle: 'टेक्निशियन पोर्टल',
    portalSubtitle: 'उपलब्धता, प्रोफाइल आणि लाइव्ह लोकेशन',
    signOut: 'लॉग आउट',
    languageLabel: 'भाषा',
    navDashboard: 'डॅशबोर्ड',
    navProfile: 'प्रोफाइल',
    navLocation: 'लोकेशन',
    navOffers: 'ऑफर आणि कामे',
    navEarnings: 'कमाई',
    navSupport: 'मदत',
    loginHeading: 'QuickFix टेक्निशियन पोर्टल',
    loginHelp: 'तुमच्या नोंदणीकृत फोन नंबरने लॉग इन करा. फक्त मंजूर आणि सक्रिय टेक्निशियनच ऑनलाइन जाऊ शकतात.',
    phoneLabel: 'नोंदणीकृत फोन नंबर (E.164)',
    passwordLabel: 'पासवर्ड',
    phoneValidationError: 'नोंदणीकृत फोन नंबर E.164 फॉरमॅटमध्ये टाका (उदा. +919000000001).',
    signIn: 'लॉग इन करा',
    signingIn: 'लॉग इन होत आहे…',
    signInFailed: 'लॉग इन होऊ शकले नाही. कृपया पुन्हा प्रयत्न करा.',
    bannerLocationOn: 'लोकेशन शेअरिंग सुरू आहे (LOCATION SHARING ON)',
    bannerReconnecting: 'नेटवर्क बंद — लोकेशन पुन्हा पाठवत आहोत (लाइव्ह नाही)',
    bannerStaleWarning: 'लोकेशन जुने झाले आहे — अपडेट आवश्यक आहे',
    bannerDegradedWarning: 'लोकेशन सुरू आहे — जीपीएस अचूकता कमी आहे',
    lastUpdated: 'शेवटचे अपडेट',
    accuracyMeters: 'अचूकता',
    neverUpdated: 'जीपीएस सिग्नलची प्रतीक्षा…',
    goOfflineNow: 'ऑफलाइन व्हा',
    dashboardHeading: 'टेक्निशियन डॅशबोर्ड',
    availabilityHeading: 'उपलब्धता आणि लाइव्ह लोकेशन',
    presenceStatusLabel: 'उपस्थिती स्थिती',
    locationStateLabel: 'लोकेशन स्थिती',
    sessionExpiresAt: 'ऑनलाइन सत्र संपेल',
    renewSession: 'सत्र वाढवा',
    goOnline: 'ऑनलाइन जा (GO ONLINE)',
    goOffline: 'ऑफलाइन व्हा (GO OFFLINE)',
    pauseAvailability: 'थांबा (Pause)',
    resumeAvailability: 'पुन्हा सुरू करा',
    consentTitle: 'ऑनलाइन जाण्यापूर्वी',
    consentBody:
      'आझाद नगर / अंधेरी वेस्ट मध्ये जवळचे काम देण्यासाठी तुम्ही ऑनलाइन असतानाच QuickFix तुमचे ब्राउझर लोकेशन वापरते. ऑफलाइन होताच शेअरिंग तात्काळ थांबते.',
    consentLimitation:
      'ब्राउझर मर्यादा: ऑनलाइन असताना हे पोर्टल उघडे ठेवा. स्क्रीन लॉक किंवा ब्राउझर बंद केल्यास बॅकग्राउंड ट्रॅकिंगची हमी नाही.',
    consentActionStart: 'लोकेशन परवानगी द्या आणि ऑनलाइन जा',
    notEligibleTitle: 'ऑनलाइन जाण्यापूर्वी खालील अटी पूर्ण करा:',
    profileCompletion: 'प्रोफाइल पूर्णता',
    summaryActiveJobTitle: 'सुरू असलेले काम',
    summaryPendingOffersTitle: 'प्रलंबित ऑफर',
    summaryWeeklyDuesTitle: 'साप्ताहिक कमिशन बाकी',
    placeholderNotice: 'प्लेसहोल्डर — ही सुविधा पुढील टप्प्यात सुरू होईल.',
    testModeNotice: 'TEST MODE / PLACEHOLDER — कोणतेही खरे पैसे किंवा ग्राहक डेटा नाही.',
    profileHeading: 'प्रोफाइल, कौशल्ये आणि पडताळणी',
    displayNameLabel: 'नाव',
    experienceYearsLabel: 'अनुभव (वर्षे)',
    bioLabel: 'थोडक्यात माहिती',
    preferredLanguageLabel: 'पसंतीची भाषा',
    spokenLanguagesLabel: 'बोलता येणाऱ्या भाषा (उदा. en,hi,mr)',
    emergencyNameLabel: 'आपत्कालीन संपर्क नाव',
    emergencyPhoneLabel: 'आपत्कालीन फोन नंबर',
    skillsHeading: 'सेवा कौशल्ये',
    serviceAreasHeading: 'सेवा क्षेत्रे',
    verifiedBadge: 'पडताळलेले',
    pendingBadge: 'पडताळणी प्रलंबित',
    saveProfile: 'प्रोफाइल सेव्ह करा',
    savingProfile: 'सेव्ह होत आहे…',
    profileSaved: 'प्रोफाइल यशस्वीरित्या सेव्ह झाले.',
    termsHeading: 'टेक्निशियन अटी आणि संमती',
    termsPlaceholderBadge: 'प्लेसहोल्डर — कायदेशीर सल्ला नाही (TEST MODE)',
    termsBody:
      'मी QuickFix पायलट अटी, ऑनलाइन असताना पोर्टल लोकेशन शेअरिंग, अचूक काम/पेमेंट नोंद आणि सुरक्षा नियमांशी सहमत आहे.',
    termsAcceptedAt: 'सध्याचा करार स्वीकारला',
    acceptTermsButton: 'करार स्वीकारा',
    documentsHeading: 'पडताळणी कागदपत्रे (खाजगी स्टोरेज)',
    documentsTestModeHint:
      'TEST MODE: फक्त चाचणी JPEG, PNG, WEBP किंवा PDF अपलोड करा (कमाल 5 MB). खरे आधार/पॅन अपलोड करू नका.',
    documentTypeLabel: 'कागदपत्राचा प्रकार',
    documentFileLabel: 'फाईल निवडा',
    uploadDocumentButton: 'कागदपत्र अपलोड करा',
    uploadingDocument: 'अपलोड होत आहे…',
    noDocumentsYet: 'अद्याप कोणतेही कागदपत्र अपलोड केलेले नाही.',
    locationHeading: 'लाइव्ह लोकेशन शेअरिंग',
    locationWhyHeading: 'QuickFix लोकेशन का विचारते',
    locationModeHeading: 'अपडेट कालावधी मोड',
    modeWaiting: 'कामाची प्रतीक्षा',
    modeEnRoute: 'ग्राहकाकडे जाताना',
    telemetryHeading: 'लाइव्ह जीपीएस माहिती',
    retryQueueNotice: 'नेटवर्क परत आल्यावर लोकेशन पुन्हा पाठवले जाईल.',
    throttledNotice: 'बॅटरी वाचवण्यासाठी अगदी लहान बदल थांबवला गेला.',
    errGeolocationUnsupported: 'हा ब्राउझर लोकेशन सेवा समर्थित करत नाही.',
    errPermissionDenied: 'लोकेशन परवानगी नाकारली आहे. ऑनलाइन जाण्यासाठी परवानगी सुरू करा.',
    errGpsUnavailable: 'जीपीएस बंद किंवा अनुपलब्ध आहे. कृपया फोनचे जीपीएस सुरू करा.',
    errGpsTimeout: 'जीपीएस सिग्नल मिळण्यास वेळ संपला. मोकळ्या जागेत पुन्हा प्रयत्न करा.',
    errPoorAccuracy: 'जीपीएस अचूकता सध्या कमी आहे. सिग्नल सुधारण्याची प्रतीक्षा करा.',
    errNetworkRetry: 'नेटवर्क बंद आहे. अपडेट सुरू होईपर्यंत लाइव्ह स्थिती दाखवली जाणार नाही.',
    errOnlineFailed: 'ऑनलाइन जाता आले नाही. मंजुरी, अटी आणि जीपीएस तपासा.',
    offersHeading: 'कामाच्या ऑफर आणि सक्रिय कामे',
    offersPlaceholderBody:
      'प्लेसहोल्डर (टप्पे 5–6): जवळच्या बुकिंग ऑफर, 15 सेकंद स्वीकृती, आगमन OTP आणि कोटेशन येथे दिसतील.',
    earningsHeading: 'कमाई आणि साप्ताहिक कमिशन बाकी',
    earningsPlaceholderBody:
      'TEST MODE / PLACEHOLDER (टप्पा 7): मजुरी कमाई, 12% कमिशन आणि UPI UTR पावती येथे दिसेल.',
    supportHeading: 'टेक्निशियन मदत',
    supportCategoryLabel: 'समस्या प्रकार',
    supportDescriptionLabel: 'समस्येचे वर्णन लिहा',
    supportSubmitButton: 'मदत विनंती पाठवा',
    supportSubmitted: 'मदत तिकीट नोंदवले गेले आहे.',
    supportHistoryHeading: 'अलीकडील मदत तिकिटे',
    noSupportTickets: 'अद्याप कोणतेही मदत तिकीट नाही.',
    loadingLabel: 'लोड होत आहे…',
    refreshLabel: 'रिफ्रेश करा',
  },
};
