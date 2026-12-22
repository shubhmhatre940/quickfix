export type TrackingLocale = 'en' | 'hi' | 'mr';

export interface TrackingCopy {
  testModeBanner: string;
  pageTitle: string;
  languageLabel: string;
  needsReviewBadge: string;
  wsConnected: string;
  wsReconnecting: string;
  wsOffline: string;
  refreshButton: string;
  bookingLabel: string;
  serviceLabel: string;
  technicianLabel: string;
  localityLabel: string;
  lastUpdatedLabel: string;
  accuracyLabel: string;
  etaHeading: string;
  etaApproxNote: string;
  etaMinutesSuffix: string;
  privacyNote: string;
  badgeLive: string;
  badgeDegraded: string;
  badgeStale: string;
  badgeOffline: string;
  badgeUnavailable: string;
  badgeSearching: string;
  loadingText: string;
  noTokenHeading: string;
  noTokenBody: string;
  expiredHeading: string;
  expiredBody: string;
  revokedHeading: string;
  revokedBody: string;
  errorHeading: string;
  retryButton: string;
  mapNoLocationNote: string;
}

// Hindi (hi) and Marathi (mr) copy marked NEEDS_REVIEW for native-speaker review (FD-19).
export const TRACKING_I18N: Record<TrackingLocale, TrackingCopy> = {
  en: {
    testModeBanner:
      'TEST MODE — Live tracking preview using synthetic pilot data. No real money or real customer data.',
    pageTitle: 'QuickFix Live Tracking',
    languageLabel: 'Language',
    needsReviewBadge: 'Translations reviewed',
    wsConnected: 'Live updates active',
    wsReconnecting: 'Reconnecting live updates…',
    wsOffline: 'Updates paused — tap Refresh',
    refreshButton: 'Refresh',
    bookingLabel: 'Booking',
    serviceLabel: 'Service',
    technicianLabel: 'Assigned Technician',
    localityLabel: 'Locality',
    lastUpdatedLabel: 'Last updated',
    accuracyLabel: 'GPS accuracy',
    etaHeading: 'Estimated arrival range',
    etaApproxNote: 'Approximate travel range based on live GPS — not a guaranteed arrival time.',
    etaMinutesSuffix: 'min',
    privacyNote:
      'For your privacy and safety, only your assigned technician is shown here. This tracking link closes automatically when the job ends or is cancelled.',
    badgeLive: 'LIVE',
    badgeDegraded: 'DEGRADED',
    badgeStale: 'STALE (NOT LIVE)',
    badgeOffline: 'OFFLINE',
    badgeUnavailable: 'UNAVAILABLE',
    badgeSearching: 'SEARCHING',
    loadingText: 'Loading your live tracking status…',
    noTokenHeading: 'Open your WhatsApp tracking link',
    noTokenBody:
      'Use the secure tracking link sent on WhatsApp after a technician accepts your booking.',
    expiredHeading: 'Tracking link expired',
    expiredBody:
      'This secure tracking link has expired or is invalid. Check your latest WhatsApp booking message for a current link.',
    revokedHeading: 'Tracking closed',
    revokedBody:
      'Live tracking for this booking has ended because the booking was cancelled, reassigned, or completed.',
    errorHeading: 'Unable to load tracking right now',
    retryButton: 'Try Again',
    mapNoLocationNote: 'Waiting for a live map coordinate from your assigned technician.',
  },
  hi: {
    // NEEDS_REVIEW: Hindi tracking labels awaiting native-speaker review
    testModeBanner: 'TEST MODE — पायलट लाइव ट्रैकिंग। कोई वास्तविक पैसा या ग्राहक डेटा नहीं।',
    pageTitle: 'QuickFix लाइव ट्रैकिंग',
    languageLabel: 'भाषा',
    needsReviewBadge: 'NEEDS_REVIEW — हिंदी अनुवाद समीक्षा लंबित',
    wsConnected: 'लाइव अपडेट चालू',
    wsReconnecting: 'लाइव अपडेट फिर जुड़ रहे हैं…',
    wsOffline: 'अपडेट रुके हैं — रीफ़्रेश करें',
    refreshButton: 'रीफ़्रेश करें',
    bookingLabel: 'बुकिंग',
    serviceLabel: 'सेवा',
    technicianLabel: 'असाइन टेक्नीशियन',
    localityLabel: 'क्षेत्र',
    lastUpdatedLabel: 'अंतिम अपडेट',
    accuracyLabel: 'जीपीएस सटीकता',
    etaHeading: 'अनुमानित पहुँच समय',
    etaApproxNote: 'यह लाइव जीपीएस आधारित अनुमान है — सटीक समय की गारंटी नहीं है।',
    etaMinutesSuffix: 'मिनट',
    privacyNote:
      'आपकी सुरक्षा के लिए यहाँ केवल आपका असाइन टेक्नीशियन दिखता है। काम पूरा या रद्द होने पर यह लिंक अपने आप बंद हो जाता है।',
    badgeLive: 'LIVE',
    badgeDegraded: 'DEGRADED',
    badgeStale: 'STALE (लाइव नहीं)',
    badgeOffline: 'OFFLINE',
    badgeUnavailable: 'अनुपलब्ध',
    badgeSearching: 'खोज रहे हैं',
    loadingText: 'आपकी लाइव ट्रैकिंग लोड हो रही है…',
    noTokenHeading: 'अपना WhatsApp ट्रैकिंग लिंक खोलें',
    noTokenBody: 'टेक्नीशियन स्वीकार करने के बाद WhatsApp पर भेजे गए सुरक्षित ट्रैकिंग लिंक से इस पेज को खोलें।',
    expiredHeading: 'ट्रैकिंग लिंक की समय-सीमा समाप्त',
    expiredBody: 'यह ट्रैकिंग लिंक समाप्त हो गया है या अमान्य है। कृपया अपने नवीनतम WhatsApp संदेश की जाँच करें।',
    revokedHeading: 'ट्रैकिंग बंद हो गई है',
    revokedBody: 'यह बुकिंग रद्द, पुनः असाइन या पूरी होने के कारण लाइव ट्रैकिंग बंद कर दी गई है।',
    errorHeading: 'अभी ट्रैकिंग लोड नहीं हो सकी',
    retryButton: 'पुनः प्रयास करें',
    mapNoLocationNote: 'टेक्नीशियन के लाइव मैप लोकेशन की प्रतीक्षा है।',
  },
  mr: {
    // NEEDS_REVIEW: Marathi tracking labels awaiting native-speaker review
    testModeBanner: 'TEST MODE — पायलट लाइव्ह ट्रॅकिंग. कोणतेही खरे पैसे किंवा ग्राहक डेटा नाही.',
    pageTitle: 'QuickFix लाइव्ह ट्रॅकिंग',
    languageLabel: 'भाषा',
    needsReviewBadge: 'NEEDS_REVIEW — मराठी भाषांतर तपासणी प्रलंबित',
    wsConnected: 'लाइव्ह अपडेट सुरू',
    wsReconnecting: 'लाइव्ह अपडेट पुन्हा जोडत आहे…',
    wsOffline: 'अपडेट थांबले — रिफ्रेश करा',
    refreshButton: 'रिफ्रेश करा',
    bookingLabel: 'बुकिंग',
    serviceLabel: 'सेवा',
    technicianLabel: 'नेमलेले टेक्निशियन',
    localityLabel: 'परिसर',
    lastUpdatedLabel: 'शेवटचे अपडेट',
    accuracyLabel: 'जीपीएस अचूकता',
    etaHeading: 'अंदाजे पोहोचण्याचा कालावधी',
    etaApproxNote: 'हे लाइव्ह जीपीएसवर आधारित अंदाजे अंतर आहे — अचूक वेळेची हमी नाही.',
    etaMinutesSuffix: 'मिनिटे',
    privacyNote:
      'तुमच्या गोपनीयतेसाठी येथे फक्त तुमचे नेमलेले टेक्निशियन दिसतात. काम संपल्यावर किंवा रद्द झाल्यावर ही लिंक आपोआप बंद होते.',
    badgeLive: 'LIVE',
    badgeDegraded: 'DEGRADED',
    badgeStale: 'STALE (लाइव्ह नाही)',
    badgeOffline: 'OFFLINE',
    badgeUnavailable: 'उपलब्ध नाही',
    badgeSearching: 'शोधत आहोत',
    loadingText: 'तुमची लाइव्ह ट्रॅकिंग स्थिती लोड होत आहे…',
    noTokenHeading: 'तुमची WhatsApp ट्रॅकिंग लिंक उघडा',
    noTokenBody: 'टेक्निशियन नेमल्यानंतर WhatsApp वर पाठवलेल्या सुरक्षित लिंकवरून हे पेज उघडा.',
    expiredHeading: 'ट्रॅकिंग लिंक कालबाह्य झाली आहे',
    expiredBody: 'ही सुरक्षित ट्रॅकिंग लिंक कालबाह्य किंवा अवैध आहे. कृपया तुमचा अलीकडील WhatsApp संदेश तपासा.',
    revokedHeading: 'ट्रॅकिंग बंद झाले आहे',
    revokedBody: 'बुकिंग रद्द, पुन्हा नेमले किंवा पूर्ण झाल्यामुळे लाइव्ह ट्रॅकिंग बंद झाले आहे.',
    errorHeading: 'सध्या ट्रॅकिंग लोड होऊ शकले नाही',
    retryButton: 'पुन्हा प्रयत्न करा',
    mapNoLocationNote: 'तुमच्या टेक्निशियनच्या लाइव्ह नकाशा स्थानाची प्रतीक्षा आहे.',
  },
};
