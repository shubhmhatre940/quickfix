export type AdminMapLocale = 'en' | 'hi' | 'mr';

export interface LiveMapCopy {
  heading: string;
  subtitle: string;
  needsReviewBadge: string;
  languageLabel: string;
  refreshButton: string;
  wsConnected: string;
  wsReconnecting: string;
  wsDisconnected: string;
  auditNotice: string;
  statOnline: string;
  statLive: string;
  statDegraded: string;
  statStale: string;
  statOpenRequests: string;
  statAlerts: string;
  alertQueueHeading: string;
  alertQueueEmpty: string;
  retryDispatch: string;
  inspectAndAssign: string;
  mapHeading: string;
  mapLegend: string;
  techniciansHeading: string;
  noTechnicians: string;
  openRequestsHeading: string;
  noOpenRequests: string;
  detailHeading: string;
  selectRequestHint: string;
  waveHistoryHeading: string;
  offerHistoryHeading: string;
  noOffersYet: string;
  manualAssignHeading: string;
  selectTechnicianLabel: string;
  chooseTechnicianPlaceholder: string;
  assignReasonLabel: string;
  assignReasonPlaceholder: string;
  assignSubmit: string;
  assignReasonRequired: string;
  assignTechRequired: string;
  badgeLive: string;
  badgeDegraded: string;
  badgeStale: string;
  badgeOffline: string;
  loadingLabel: string;
  loadErrorFallback: string;
}

// Hindi (hi) and Marathi (mr) operational labels are marked NEEDS_REVIEW for native-speaker review.
export const LIVE_MAP_I18N: Record<AdminMapLocale, LiveMapCopy> = {
  en: {
    heading: 'Live Operations Map & Dispatch Control',
    subtitle:
      'Real-time technician presence, progressive dispatch waves, NO_TECHNICIAN alerts, and audited manual assignment.',
    needsReviewBadge: 'Translations reviewed',
    languageLabel: 'Display language',
    refreshButton: 'Refresh Snapshot',
    wsConnected: 'Live Stream Connected',
    wsReconnecting: 'Reconnecting Live Stream…',
    wsDisconnected: 'Live Stream Offline (Manual Refresh)',
    auditNotice: 'Access to the live operations map and every manual assignment is audit-logged.',
    statOnline: 'Online Techs',
    statLive: 'LIVE GPS',
    statDegraded: 'DEGRADED GPS',
    statStale: 'STALE (NOT LIVE)',
    statOpenRequests: 'Open Requests',
    statAlerts: 'NO_TECHNICIAN Alerts',
    alertQueueHeading: 'NO_TECHNICIAN Alert Queue',
    alertQueueEmpty: 'No requests currently waiting in the NO_TECHNICIAN alert queue.',
    retryDispatch: 'Retry Dispatch',
    inspectAndAssign: 'Inspect & Assign',
    mapHeading: 'Service Area Map (Azad Nagar / Andheri West)',
    mapLegend: 'Green = LIVE · Amber = DEGRADED · Red = STALE (NOT LIVE) · Blue = Open Request',
    techniciansHeading: 'Technicians & Location Freshness',
    noTechnicians: 'No technicians are currently reporting presence.',
    openRequestsHeading: 'Open Service Requests',
    noOpenRequests: 'No open dispatch requests right now.',
    detailHeading: 'Request Detail, Offer History & Manual Assignment',
    selectRequestHint: 'Select an open request or alert to inspect offer history and assign.',
    waveHistoryHeading: 'Dispatch Wave Rounds',
    offerHistoryHeading: 'Offer History',
    noOffersYet: 'No technician offers have been sent yet for this request.',
    manualAssignHeading: 'Manual Assignment (Audit Logged)',
    selectTechnicianLabel: 'Assign Technician',
    chooseTechnicianPlaceholder: '— Select a technician —',
    assignReasonLabel: 'Mandatory Assignment Reason',
    assignReasonPlaceholder: 'Explain why this booking is being manually assigned (min 3 chars)',
    assignSubmit: 'Confirm Manual Assignment',
    assignReasonRequired: 'A mandatory reason (at least 3 characters) is required.',
    assignTechRequired: 'Please select a technician to assign.',
    badgeLive: 'LIVE',
    badgeDegraded: 'DEGRADED',
    badgeStale: 'STALE (NOT LIVE)',
    badgeOffline: 'OFFLINE',
    loadingLabel: 'Loading live operations snapshot…',
    loadErrorFallback: 'Unable to load live operations map.',
  },
  hi: {
    // NEEDS_REVIEW: draft Hindi translation awaiting native-speaker review
    heading: 'लाइव ऑपरेशंस मैप और डिस्पैच नियंत्रण',
    subtitle: 'रीयल-टाइम टेक्नीशियन उपस्थिति, डिस्पैच वेव्स, NO_TECHNICIAN अलर्ट और ऑडिटेड मैनुअल असाइनमेंट।',
    needsReviewBadge: 'NEEDS_REVIEW — हिंदी अनुवाद समीक्षा लंबित',
    languageLabel: 'भाषा',
    refreshButton: 'स्नैपशॉट रीफ़्रेश करें',
    wsConnected: 'लाइव स्ट्रीम जुड़ा हुआ है',
    wsReconnecting: 'लाइव स्ट्रीम पुनः जुड़ रहा है…',
    wsDisconnected: 'लाइव स्ट्रीम बंद (मैनुअल रीफ़्रेश)',
    auditNotice: 'लाइव मैप एक्सेस और हर मैनुअल असाइनमेंट ऑडिट लॉग में दर्ज होता है।',
    statOnline: 'ऑनलाइन टेक्नीशियन',
    statLive: 'LIVE जीपीएस',
    statDegraded: 'DEGRADED जीपीएस',
    statStale: 'STALE (लाइव नहीं)',
    statOpenRequests: 'सक्रिय बुकिंग',
    statAlerts: 'NO_TECHNICIAN अलर्ट',
    alertQueueHeading: 'NO_TECHNICIAN अलर्ट कतार',
    alertQueueEmpty: 'वर्तमान में NO_TECHNICIAN अलर्ट कतार खाली है।',
    retryDispatch: 'डिस्पैच पुनः प्रयास करें',
    inspectAndAssign: 'विवरण देखें और असाइन करें',
    mapHeading: 'सेवा क्षेत्र मानचित्र (आज़ाद नगर / अंधेरी वेस्ट)',
    mapLegend: 'हरा = LIVE · पीला = DEGRADED · लाल = STALE (लाइव नहीं) · नीला = सक्रिय बुकिंग',
    techniciansHeading: 'टेक्नीशियन और लोकेशन स्थिति',
    noTechnicians: 'वर्तमान में कोई टेक्नीशियन ऑनलाइन नहीं है।',
    openRequestsHeading: 'सक्रिय सेवा अनुरोध',
    noOpenRequests: 'अभी कोई सक्रिय डिस्पैच अनुरोध नहीं है।',
    detailHeading: 'अनुरोध विवरण, ऑफ़र इतिहास और मैनुअल असाइनमेंट',
    selectRequestHint: 'ऑफ़र इतिहास देखने के लिए किसी बुकिंग का चयन करें।',
    waveHistoryHeading: 'डिस्पैच वेव राउंड',
    offerHistoryHeading: 'ऑफ़र इतिहास',
    noOffersYet: 'इस अनुरोध के लिए अभी तक कोई ऑफ़र नहीं भेजा गया है।',
    manualAssignHeading: 'मैनुअल असाइनमेंट (ऑडिट लॉग्ड)',
    selectTechnicianLabel: 'टेक्नीशियन चुनें',
    chooseTechnicianPlaceholder: '— टेक्नीशियन चुनें —',
    assignReasonLabel: 'अनिवार्य कारण',
    assignReasonPlaceholder: 'मैनुअल असाइनमेंट का कारण लिखें (कम से कम 3 अक्षर)',
    assignSubmit: 'मैनुअल असाइनमेंट पक्का करें',
    assignReasonRequired: 'कम से कम 3 अक्षरों का कारण दर्ज करना आवश्यक है।',
    assignTechRequired: 'कृपया एक टेक्नीशियन चुनें।',
    badgeLive: 'LIVE',
    badgeDegraded: 'DEGRADED',
    badgeStale: 'STALE (लाइव नहीं)',
    badgeOffline: 'OFFLINE',
    loadingLabel: 'लाइव ऑपरेशंस डेटा लोड हो रहा है…',
    loadErrorFallback: 'लाइव ऑपरेशंस मैप लोड नहीं हो सका।',
  },
  mr: {
    // NEEDS_REVIEW: draft Marathi translation awaiting native-speaker review
    heading: 'लाइव्ह ऑपरेशन्स मॅप आणि डिस्पॅच नियंत्रण',
    subtitle: 'रिअल-टाइम टेक्निशियन उपस्थिती, डिस्पॅच वेव्ह्स, NO_TECHNICIAN अलर्ट आणि ऑडिटेड मॅन्युअल असाइनमेंट.',
    needsReviewBadge: 'NEEDS_REVIEW — मराठी भाषांतर तपासणी प्रलंबित',
    languageLabel: 'भाषा',
    refreshButton: 'स्नॅपशॉट रिफ्रेश करा',
    wsConnected: 'लाइव्ह स्ट्रीम जोडलेले आहे',
    wsReconnecting: 'लाइव्ह स्ट्रीम पुन्हा जोडत आहे…',
    wsDisconnected: 'लाइव्ह स्ट्रीम बंद (मॅन्युअल रिफ्रेश)',
    auditNotice: 'लाइव्ह मॅप प्रवेश आणि प्रत्येक मॅन्युअल असाइनमेंट ऑडिट लॉगमध्ये नोंदवले जाते.',
    statOnline: 'ऑनलाइन टेक्निशियन',
    statLive: 'LIVE जीपीएस',
    statDegraded: 'DEGRADED जीपीएस',
    statStale: 'STALE (लाइव्ह नाही)',
    statOpenRequests: 'खुल्या विनंत्या',
    statAlerts: 'NO_TECHNICIAN अलर्ट',
    alertQueueHeading: 'NO_TECHNICIAN अलर्ट रांग',
    alertQueueEmpty: 'सध्या NO_TECHNICIAN अलर्ट रांगेत कोणतीही विनंती नाही.',
    retryDispatch: 'डिस्पॅच पुन्हा प्रयत्न करा',
    inspectAndAssign: 'तपशील पहा आणि नेमणूक करा',
    mapHeading: 'सेवा क्षेत्र नकाशा (आझाद नगर / अंधेरी वेस्ट)',
    mapLegend: 'हिरवा = LIVE · पिवळा = DEGRADED · लाल = STALE (लाइव्ह नाही) · निळा = खुली विनंती',
    techniciansHeading: 'टेक्निशियन आणि लोकेशन ताजेपणा',
    noTechnicians: 'सध्या कोणतेही टेक्निशियन उपस्थिती नोंदवत नाहीत.',
    openRequestsHeading: 'सक्रिय सेवा विनंत्या',
    noOpenRequests: 'सध्या कोणतीही सक्रिय डिस्पॅच विनंती नाही.',
    detailHeading: 'विनंती तपशील, ऑफर इतिहास आणि मॅन्युअल नेमणूक',
    selectRequestHint: 'ऑफर इतिहास पाहण्यासाठी कोणतीही विनंती निवडा.',
    waveHistoryHeading: 'डिस्पॅच वेव्ह फेऱ्या',
    offerHistoryHeading: 'ऑफर इतिहास',
    noOffersYet: 'या विनंतीसाठी अद्याप कोणतीही ऑफर पाठवलेली नाही.',
    manualAssignHeading: 'मॅन्युअल नेमणूक (ऑडिट लॉग्ड)',
    selectTechnicianLabel: 'टेक्निशियन निवडा',
    chooseTechnicianPlaceholder: '— टेक्निशियन निवडा —',
    assignReasonLabel: 'अनिवार्य कारण',
    assignReasonPlaceholder: 'मॅन्युअल नेमणुकीचे कारण लिहा (किमान 3 अक्षरे)',
    assignSubmit: 'मॅन्युअल नेमणूक निश्चित करा',
    assignReasonRequired: 'किमान 3 अक्षरांचे कारण देणे अनिवार्य आहे.',
    assignTechRequired: 'कृपया नेमणुकीसाठी टेक्निशियन निवडा.',
    badgeLive: 'LIVE',
    badgeDegraded: 'DEGRADED',
    badgeStale: 'STALE (लाइव्ह नाही)',
    badgeOffline: 'OFFLINE',
    loadingLabel: 'लाइव्ह ऑपरेशन्स डेटा लोड होत आहे…',
    loadErrorFallback: 'लाइव्ह ऑपरेशन्स मॅप लोड होऊ शकला नाही.',
  },
};
