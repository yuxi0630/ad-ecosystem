export function createDelivery({ request, siteCode, initializePersonalization }) {
  let configuration;
  let adQueue = Promise.resolve();
  const placements = new Map();

  async function getConfiguration() {
    configuration ??= request('/ad-config').catch(() => {
      configuration = undefined;
      return null;
    });
    return configuration;
  }

  return {
    requestAd(positionCode, contextCategory = '', placement = positionCode) {
      const deliver = async () => {
        try {
          if (placement?.active === false) return null;
          if ((await initializePersonalization()).redirecting) return null;
          const config = await getConfiguration();
          const code = siteCode || config?.siteCode;
          const position = config?.positions?.find(position => (position.mountPoint || position.positionCode) === positionCode);
          if (!code || !Number.isSafeInteger(position?.adSlotId) || position.adSlotId <= 0) return null;
          if (placement?.active === false) return null;
          const excluded = new Set([...placements.entries()].filter(([owner]) => owner !== placement).map(([, ad]) => ad.adId));
          const params = new URLSearchParams({ siteCode: code, positionCode: position.positionCode, adSlotId: position.adSlotId, contextCategory });
          for (const id of excluded) params.append('excludeAdIds', id);
          const ad = await request('/ad?' + params);
          if (placement?.active === false || !Number.isSafeInteger(ad?.adId) || ad.adId <= 0 || excluded.has(ad.adId)) return null;
          placements.set(placement, ad);
          return { ...ad, slotCode: positionCode };
        } catch {
          return null;
        }
      };
      const result = adQueue.then(deliver, deliver);
      adQueue = result.then(() => {}, () => {});
      return result;
    },
    releaseAd(placement) { placements.delete(placement); },
  };
}
