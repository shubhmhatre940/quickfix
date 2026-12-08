import { useEffect, useState } from 'react';
import { technicianApi } from '../api/client';

const DEFAULT_NOTICE =
  'TEST MODE / PLACEHOLDER — Do not use real money, real customer data, or real KYC documents.';

export function TestModeBanner() {
  const [visible, setVisible] = useState(true);
  const [notice, setNotice] = useState(DEFAULT_NOTICE);

  useEffect(() => {
    let active = true;
    technicianApi
      .getRuntimeStatus()
      .then((status) => {
        if (!active) return;
        setVisible(status.testModeBannerEnabled ?? true);
        if (status.notice) setNotice(status.notice);
      })
      .catch(() => {
        if (active) setVisible(true);
      });
    return () => {
      active = false;
    };
  }, []);

  if (!visible) {
    return null;
  }

  return (
    <div className="qf-banner" role="status">
      {notice}
    </div>
  );
}
