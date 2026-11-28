package com.soulrune.adspeed.core;

/**
 * Ad SDK hook tables. "Ready" checks return false; where an SDK has none, load/show is
 * skipped. Missing classes or methods are ignored.
 */
public final class AdTables {
    private AdTables() {}

    /** What to replace a method with. */
    public enum Stub {
        /** boolean/Boolean -> false. */
        FALSE,
        /** boolean/Boolean -> true. */
        TRUE,
        /** object -> null. */
        NULL,
        /** void: skip. */
        VOID,
        /** void: skip and hide the banner view. */
        VOID_HIDE
    }

    public static final class Entry {
        public final String cls;
        public final String method;
        public final Stub stub;

        Entry(String cls, String method, Stub stub) {
            this.cls = cls;
            this.method = method;
            this.stub = stub;
        }
    }

    private static Entry e(String cls, String method, Stub stub) {
        return new Entry(cls, method, stub);
    }

    private static final Stub F = Stub.FALSE, N = Stub.NULL, V = Stub.VOID, H = Stub.VOID_HIDE;

    /** All overloads, including inherited ones. */
    public static final Entry[] BLOCK = {
        // ---- Google Mobile Ads
        e("com.google.android.gms.ads.BaseAdView", "loadAd", H),                 // AdView, AdManagerAdView
        e("com.google.android.gms.ads.AdLoader", "loadAd", V),                   // native ads
        e("com.google.android.gms.ads.AdLoader", "loadAds", V),
        e("com.google.android.gms.ads.interstitial.InterstitialAd", "load", V),
        e("com.google.android.gms.ads.interstitial.InterstitialAd", "isAdAvailable", F),
        e("com.google.android.gms.ads.interstitial.InterstitialAd", "pollAd", N),
        e("com.google.android.gms.ads.admanager.AdManagerInterstitialAd", "load", V),
        e("com.google.android.gms.ads.rewarded.RewardedAd", "load", V),
        e("com.google.android.gms.ads.rewarded.RewardedAd", "isAdAvailable", F),
        e("com.google.android.gms.ads.rewarded.RewardedAd", "pollAd", N),
        e("com.google.android.gms.ads.rewardedinterstitial.RewardedInterstitialAd", "load", V),
        e("com.google.android.gms.ads.appopen.AppOpenAd", "load", V),
        e("com.google.android.gms.ads.appopen.AppOpenAd", "isAdAvailable", F),
        e("com.google.android.gms.ads.appopen.AppOpenAd", "pollAd", N),
        // Preloader API
        e("com.google.android.gms.ads.interstitial.InterstitialAdPreloader", "start", F),
        e("com.google.android.gms.ads.interstitial.InterstitialAdPreloader", "isAdAvailable", F),
        e("com.google.android.gms.ads.interstitial.InterstitialAdPreloader", "pollAd", N),
        e("com.google.android.gms.ads.rewarded.RewardedAdPreloader", "start", F),
        e("com.google.android.gms.ads.rewarded.RewardedAdPreloader", "isAdAvailable", F),
        e("com.google.android.gms.ads.rewarded.RewardedAdPreloader", "pollAd", N),
        e("com.google.android.gms.ads.appopen.AppOpenAdPreloader", "start", F),
        e("com.google.android.gms.ads.appopen.AppOpenAdPreloader", "isAdAvailable", F),
        e("com.google.android.gms.ads.appopen.AppOpenAdPreloader", "pollAd", N),

        // ---- GMA Next-Gen SDK
        e("com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAd", "load", V),
        e("com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAd", "loadFromAdResponse", V),
        e("com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAd", "load", V),
        e("com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAd", "loadFromAdResponse", V),
        e("com.google.android.libraries.ads.mobile.sdk.rewardedinterstitial.RewardedInterstitialAd", "load", V),
        e("com.google.android.libraries.ads.mobile.sdk.rewardedinterstitial.RewardedInterstitialAd", "loadFromAdResponse", V),
        e("com.google.android.libraries.ads.mobile.sdk.appopen.AppOpenAd", "load", V),
        e("com.google.android.libraries.ads.mobile.sdk.appopen.AppOpenAd", "loadFromAdResponse", V),
        e("com.google.android.libraries.ads.mobile.sdk.banner.BannerAd", "load", V),
        e("com.google.android.libraries.ads.mobile.sdk.banner.BannerAd", "loadFromAdResponse", V),
        e("com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoader", "load", V),
        e("com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdPreloader", "start", F),
        e("com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdPreloader", "isAdAvailable", F),
        e("com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdPreloader", "pollAd", N),
        e("com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAdPreloader", "start", F),
        e("com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAdPreloader", "isAdAvailable", F),
        e("com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAdPreloader", "pollAd", N),
        e("com.google.android.libraries.ads.mobile.sdk.rewardedinterstitial.RewardedInterstitialAdPreloader", "start", F),
        e("com.google.android.libraries.ads.mobile.sdk.rewardedinterstitial.RewardedInterstitialAdPreloader", "isAdAvailable", F),
        e("com.google.android.libraries.ads.mobile.sdk.rewardedinterstitial.RewardedInterstitialAdPreloader", "pollAd", N),
        e("com.google.android.libraries.ads.mobile.sdk.appopen.AppOpenAdPreloader", "start", F),
        e("com.google.android.libraries.ads.mobile.sdk.appopen.AppOpenAdPreloader", "isAdAvailable", F),
        e("com.google.android.libraries.ads.mobile.sdk.appopen.AppOpenAdPreloader", "pollAd", N),

        // ---- AppLovin MAX
        e("com.applovin.mediation.ads.MaxInterstitialAd", "isReady", F),
        e("com.applovin.mediation.ads.MaxInterstitialAd", "showAd", V),
        e("com.applovin.mediation.ads.MaxRewardedAd", "isReady", F),
        e("com.applovin.mediation.ads.MaxRewardedAd", "showAd", V),
        e("com.applovin.mediation.ads.MaxRewardedInterstitialAd", "isReady", F),
        e("com.applovin.mediation.ads.MaxRewardedInterstitialAd", "showAd", V),
        e("com.applovin.mediation.ads.MaxAppOpenAd", "isReady", F),
        e("com.applovin.mediation.ads.MaxAppOpenAd", "showAd", V),
        e("com.applovin.mediation.ads.MaxAdView", "loadAd", H),
        e("com.applovin.mediation.ads.MaxAdView", "startAutoRefresh", V),
        e("com.applovin.adview.AppLovinIncentivizedInterstitial", "isAdReadyToDisplay", F),

        // ---- ironSource 7/8 and LevelPlay 8/9
        e("com.ironsource.mediationsdk.IronSource", "isInterstitialReady", F),
        e("com.ironsource.mediationsdk.IronSource", "isRewardedVideoAvailable", F),
        e("com.ironsource.mediationsdk.IronSource", "showInterstitial", V),
        e("com.ironsource.mediationsdk.IronSource", "showRewardedVideo", V),
        e("com.ironsource.mediationsdk.IronSource", "isISDemandOnlyInterstitialReady", F),
        e("com.ironsource.mediationsdk.IronSource", "isISDemandOnlyRewardedVideoAvailable", F),
        e("com.ironsource.mediationsdk.IronSource", "showISDemandOnlyInterstitial", V),
        e("com.ironsource.mediationsdk.IronSource", "showISDemandOnlyRewardedVideo", V),
        e("com.unity3d.mediation.interstitial.LevelPlayInterstitialAd", "isAdReady", F),
        e("com.unity3d.mediation.interstitial.LevelPlayInterstitialAd", "showAd", V),
        e("com.unity3d.mediation.rewarded.LevelPlayRewardedAd", "isAdReady", F),
        e("com.unity3d.mediation.rewarded.LevelPlayRewardedAd", "showAd", V),
        e("com.unity3d.mediation.banner.LevelPlayBannerAdView", "loadAd", H),

        // ---- Unity Ads
        e("com.unity3d.ads.UnityAds", "load", V),
        e("com.unity3d.ads.UnityAds", "show", V),

        // ---- Meta Audience Network
        e("com.facebook.ads.InterstitialAd", "isAdLoaded", F),
        e("com.facebook.ads.InterstitialAd", "show", F),
        e("com.facebook.ads.RewardedVideoAd", "isAdLoaded", F),
        e("com.facebook.ads.RewardedVideoAd", "show", F),
        e("com.facebook.ads.RewardedInterstitialAd", "isAdLoaded", F),
        e("com.facebook.ads.RewardedInterstitialAd", "show", F),
        e("com.facebook.ads.AdView", "loadAd", H),
        e("com.facebook.ads.NativeAdBase", "loadAd", V),
        e("com.facebook.ads.NativeAdBase", "isAdLoaded", F),

        // ---- Liftoff / Vungle
        e("com.vungle.ads.BaseAd", "canPlayAd", F),
        e("com.vungle.ads.BaseFullscreenAd", "play", V),
        e("com.vungle.ads.VungleBannerView", "load", H),
        e("com.vungle.warren.Vungle", "canPlayAd", F),                           // 6.x
        e("com.vungle.warren.Vungle", "playAd", V),
        e("com.vungle.warren.Banners", "canPlayAd", F),

        // ---- Digital Turbine FairBid
        e("com.fyber.fairbid.ads.Interstitial", "isAvailable", F),
        e("com.fyber.fairbid.ads.Interstitial", "show", V),
        e("com.fyber.fairbid.ads.Rewarded", "isAvailable", F),
        e("com.fyber.fairbid.ads.Rewarded", "show", V),
        e("com.fyber.fairbid.ads.Banner", "show", V),

        // ---- DT Exchange
        e("com.fyber.inneractive.sdk.external.InneractiveFullscreenUnitController", "isAvailable", F),
        e("com.fyber.inneractive.sdk.external.InneractiveFullscreenUnitController", "show", V),

        // ---- Pangle
        e("com.bytedance.sdk.openadsdk.api.interstitial.PAGInterstitialAd", "loadAd", V),
        e("com.bytedance.sdk.openadsdk.api.reward.PAGRewardedAd", "loadAd", V),
        e("com.bytedance.sdk.openadsdk.api.open.PAGAppOpenAd", "loadAd", V),
        e("com.bytedance.sdk.openadsdk.api.banner.PAGBannerAd", "loadAd", V),

        // ---- Mintegral
        e("com.mbridge.msdk.out.MBRewardVideoHandler", "isReady", F),
        e("com.mbridge.msdk.out.MBRewardVideoHandler", "show", V),
        e("com.mbridge.msdk.out.MBBidRewardVideoHandler", "isBidReady", F),
        e("com.mbridge.msdk.out.MBBidRewardVideoHandler", "showFromBid", V),
        e("com.mbridge.msdk.newinterstitial.out.MBNewInterstitialHandler", "isReady", F),
        e("com.mbridge.msdk.newinterstitial.out.MBNewInterstitialHandler", "show", V),
        e("com.mbridge.msdk.newinterstitial.out.MBBidNewInterstitialHandler", "isBidReady", F),
        e("com.mbridge.msdk.newinterstitial.out.MBBidNewInterstitialHandler", "showFromBid", V),
        e("com.mbridge.msdk.newinterstitial.out.MBBidInterstitialVideoHandler", "isBidReady", F),
        e("com.mbridge.msdk.newinterstitial.out.MBBidInterstitialVideoHandler", "showFromBid", V),
        e("com.mbridge.msdk.out.MBInterstitialHandler", "show", V),
        e("com.mbridge.msdk.out.MBSplashHandler", "isReady", F),
        e("com.mbridge.msdk.out.MBSplashHandler", "show", V),
        e("com.mbridge.msdk.out.MBBannerView", "load", H),
        e("com.mbridge.msdk.out.MBBannerView", "loadFromBid", H),

        // ---- Yandex Mobile Ads
        e("com.yandex.mobile.ads.interstitial.InterstitialAdLoader", "loadAd", V),
        e("com.yandex.mobile.ads.rewarded.RewardedAdLoader", "loadAd", V),
        e("com.yandex.mobile.ads.appopenad.AppOpenAdLoader", "loadAd", V),
        e("com.yandex.mobile.ads.nativeads.NativeAdLoader", "loadAd", V),
        e("com.yandex.mobile.ads.banner.BannerAdView", "loadAd", H),

        // ---- Bigo Ads
        e("sg.bigo.ads.api.InterstitialAdLoader", "loadAd", V),
        e("sg.bigo.ads.api.RewardVideoAdLoader", "loadAd", V),
        e("sg.bigo.ads.api.SplashAdLoader", "loadAd", V),

        // ---- Smaato
        e("com.smaato.sdk.interstitial.Interstitial", "loadAd", V),
        e("com.smaato.sdk.interstitial.InterstitialAd", "isAvailableForPresentation", F),
        e("com.smaato.sdk.interstitial.InterstitialAd", "showAd", V),
        e("com.smaato.sdk.rewarded.RewardedInterstitial", "loadAd", V),
        e("com.smaato.sdk.rewarded.RewardedInterstitialAd", "isAvailableForPresentation", F),
        e("com.smaato.sdk.rewarded.RewardedInterstitialAd", "showAd", V),

        // ---- Chartboost
        e("com.chartboost.sdk.ads.Interstitial", "isCached", F),
        e("com.chartboost.sdk.ads.Interstitial", "show", V),
        e("com.chartboost.sdk.ads.Rewarded", "isCached", F),
        e("com.chartboost.sdk.ads.Rewarded", "show", V),
        e("com.chartboost.sdk.ads.Banner", "show", V),

        // ---- Tapjoy
        e("com.tapjoy.TJPlacement", "isContentReady", F),
        e("com.tapjoy.TJPlacement", "isContentAvailable", F),
        e("com.tapjoy.TJPlacement", "showContent", V),

        // ---- InMobi
        e("com.inmobi.ads.InMobiInterstitial", "isReady", F),
        e("com.inmobi.ads.InMobiInterstitial", "show", V),
        e("com.inmobi.ads.InMobiBanner", "load", H),

        // ---- AdColony
        e("com.adcolony.sdk.AdColony", "requestInterstitial", F),
        e("com.adcolony.sdk.AdColony", "requestAdView", F),
        e("com.adcolony.sdk.AdColonyInterstitial", "isExpired", Stub.TRUE),
        e("com.adcolony.sdk.AdColonyInterstitial", "show", F),

        // ---- Appodeal
        e("com.appodeal.ads.Appodeal", "isLoaded", F),
        e("com.appodeal.ads.Appodeal", "canShow", F),
        e("com.appodeal.ads.Appodeal", "show", F),
        e("com.appodeal.ads.Appodeal", "cache", V),

        // ---- Moloco (mediation adapters time out)
        e("com.moloco.sdk.publisher.Moloco", "createInterstitial", V),
        e("com.moloco.sdk.publisher.Moloco", "createRewardedInterstitial", V),
        e("com.moloco.sdk.publisher.Moloco", "createBanner", V),
        e("com.moloco.sdk.publisher.Moloco", "createBannerTablet", V),
        e("com.moloco.sdk.publisher.Moloco", "createMolocoBanner", V),
        e("com.moloco.sdk.publisher.Moloco", "createMREC", V),
        e("com.moloco.sdk.publisher.Moloco", "createNativeAd", V),

        // ---- BidMachine
        e("io.bidmachine.BidMachineAd", "isLoaded", F),
        e("io.bidmachine.BidMachineAd", "canShow", F),
        e("io.bidmachine.FullScreenAd", "show", V),

        // ---- Amazon Publisher Services
        e("com.amazon.aps.ads.ApsAdController", "isAdAvailable", F),
        e("com.amazon.aps.ads.ApsAdController", "show", V),
        e("com.amazon.aps.ads.ApsAdView", "isAdAvailable", F),
        e("com.amazon.device.ads.DTBAdInterstitial", "show", V),

        // ---- Verve / PubNative HyBid
        e("net.pubnative.lite.sdk.interstitial.HyBidInterstitialAd", "isReady", F),
        e("net.pubnative.lite.sdk.interstitial.HyBidInterstitialAd", "show", F),
        e("net.pubnative.lite.sdk.rewarded.HyBidRewardedAd", "isReady", F),
        e("net.pubnative.lite.sdk.rewarded.HyBidRewardedAd", "show", V),
        e("net.pubnative.lite.sdk.views.HyBidAdView", "load", H),

        // ---- PubMatic OpenWrap
        e("com.pubmatic.sdk.openwrap.interstitial.POBInterstitial", "isReady", F),
        e("com.pubmatic.sdk.openwrap.interstitial.POBInterstitial", "show", V),
        e("com.pubmatic.sdk.openwrap.banner.POBBannerView", "loadAd", H),

        // ---- Ogury
        e("com.ogury.ad.OguryInterstitialAd", "isLoaded", F),
        e("com.ogury.ad.OguryInterstitialAd", "show", V),
        e("com.ogury.ad.OguryRewardedAd", "isLoaded", F),
        e("com.ogury.ad.OguryRewardedAd", "show", V),
        e("com.ogury.ad.OguryThumbnailAd", "isLoaded", F),
        e("com.ogury.ad.OguryThumbnailAd", "show", V),
        e("com.ogury.ad.OguryBannerAdView", "load", H),

        // ---- MobileFuse
        e("com.mobilefuse.sdk.MobileFuseInterstitialAd", "isLoaded", F),
        e("com.mobilefuse.sdk.MobileFuseInterstitialAd", "showAd", V),
        e("com.mobilefuse.sdk.MobileFuseRewardedAd", "isLoaded", F),
        e("com.mobilefuse.sdk.MobileFuseRewardedAd", "showAd", V),
        e("com.mobilefuse.sdk.MobileFuseBannerAd", "loadAd", H),

        // ---- myTarget / VK Ads
        e("com.my.target.ads.BaseInterstitialAd", "load", V),
        e("com.my.target.ads.BaseInterstitialAd", "loadFromBid", V),
        e("com.my.target.ads.BaseInterstitialAd", "show", V),
        e("com.my.target.ads.MyTargetView", "load", H),
        e("com.my.target.ads.MyTargetView", "loadFromBid", H),

        // ---- Start.io (StartApp)
        e("com.startapp.sdk.adsbase.Ad", "isReady", F),
        e("com.startapp.sdk.adsbase.StartAppAd", "showAd", F),
        e("com.startapp.sdk.adsbase.StartAppAd", "showSplash", V),
        e("com.startapp.sdk.ads.banner.BannerBase", "loadAd", H),

        // ---- Kidoz
        e("net.kidoz.ads.fullscreen.interstial.KidozInterstitialAd", "load", V),
        e("net.kidoz.ads.fullscreen.rewarded.KidozRewardedAd", "load", V),
    };

    /** Full-screen ad activities: native players are sped up while one is alive. */
    public static final String[] AD_ACTIVITIES = {
        "com.google.android.gms.ads.AdActivity",
        "com.applovin.adview.AppLovinFullscreenActivity",
        "com.applovin.adview.AppLovinFullscreenImmersiveActivity",
        "com.ironsource.sdk.controller.ControllerActivity",
        "com.ironsource.sdk.controller.InterstitialActivity",
        "com.unity3d.ads.adplayer.FullScreenWebViewDisplay",
        "com.unity3d.services.ads.adunit.AdUnitActivity",
        "com.unity3d.services.ads.adunit.AdUnitTransparentActivity",
        "com.unity3d.services.ads.adunit.AdUnitSoftwareActivity",
        "com.unity3d.services.ads.adunit.AdUnitTransparentSoftwareActivity",
        "com.facebook.ads.AudienceNetworkActivity",
        "com.vungle.ads.internal.ui.VungleActivity",
        "com.vungle.warren.ui.VungleActivity",
        "com.mbridge.msdk.reward.player.MBRewardVideoActivity",
        "com.yandex.mobile.ads.common.AdActivity",
        "sg.bigo.ads.api.AdActivity",
        "sg.bigo.ads.api.LandscapeAdActivity",
        "sg.bigo.ads.api.CompanionAdActivity",
        "sg.bigo.ads.api.LandscapeCompanionAdActivity",
        "sg.bigo.ads.api.PopupAdActivity",
        "com.fyber.inneractive.sdk.activities.InneractiveFullscreenAdActivity",
        "com.chartboost.sdk.view.CBImpressionActivity",
        "com.inmobi.ads.rendering.InMobiAdActivity",
        "com.tapjoy.TJAdUnitActivity",
        "com.adcolony.sdk.AdColonyInterstitialActivity",
        "com.adcolony.sdk.AdColonyAdViewActivity",
        "com.smaato.sdk.interstitial.InterstitialAdActivity",
        "com.google.android.libraries.ads.mobile.sdk.common.AdActivity",
        "com.amazon.aps.ads.activity.ApsInterstitialActivity",
        "com.amazon.device.ads.DTBInterstitialActivity",
        "com.hyprmx.android.sdk.activity.HyprMXOfferViewerActivity",
        "io.bidmachine.nativead.view.VideoPlayerActivity",
        "net.pubnative.lite.sdk.interstitial.activity.MraidInterstitialActivity",
        "net.pubnative.lite.sdk.interstitial.activity.VastInterstitialActivity",
        "net.pubnative.lite.sdk.rewarded.activity.MraidRewardedActivity",
        "net.pubnative.lite.sdk.rewarded.activity.VastRewardedActivity",
        "com.fyber.inneractive.sdk.activities.InneractiveRichMediaVideoPlayerActivityCore",
        "com.mobilefuse.sdk.MobileFuseFullscreenActivity",
        "com.mobilefuse.sdk.MobileFuseFullscreenTransparentActivity",
        "com.mobilefuse.sdk.experimental.NativeInterstitialActivity",
        "com.my.target.common.MyTargetActivity",
        "com.mbridge.msdk.activity.MBCommonActivity",
        "com.startapp.sdk.ads.interstitials.OverlayActivity",
    };

    /** Activity package prefixes (Pangle, Mintegral, Moloco, Ogury). */
    public static final String[] AD_ACTIVITY_PREFIXES = {
        "com.bytedance.sdk.openadsdk.activity.",
        "com.mbridge.msdk.reward.",
        "com.moloco.sdk.xenoss.sdkdevkit.android.adrenderer.",
        "com.ogury.ad.interstitial.ui.",
    };

    /** { ExoPlayer implementation, PlaybackParameters class }. */
    public static final String[][] EXO_PLAYERS = {
        {"androidx.media3.exoplayer.ExoPlayerImpl", "androidx.media3.common.PlaybackParameters"},
        {"com.google.android.exoplayer2.ExoPlayerImpl", "com.google.android.exoplayer2.PlaybackParameters"},
        {"com.google.android.exoplayer2.SimpleExoPlayer", "com.google.android.exoplayer2.PlaybackParameters"},
    };
    /**
     * Ad SDK code roots. A store link opened with one of these in the call stack came from an ad;
     * other store links (the app's own rate / update buttons) are left alone. Game engine
     * packages that share a vendor root (com.unity3d.player) are deliberately not covered.
     */
    public static final String[] SDK_PACKAGES = {
        "com.google.android.gms.ads.", "com.google.android.libraries.ads.", "com.google.ads.",
        "com.applovin.", "com.ironsource.", "com.unity3d.ads.", "com.unity3d.services.",
        "com.unity3d.mediation.", "com.facebook.ads.", "com.vungle.", "com.liftoff.",
        "com.bytedance.sdk.openadsdk.", "com.pgl.", "com.mbridge.msdk.", "com.inmobi.",
        "com.moloco.sdk.", "com.fyber.", "com.chartboost.", "com.adcolony.", "com.appodeal.",
        "com.explorestack.", "io.bidmachine.", "com.amazon.device.ads.", "com.amazon.aps.",
        "com.yandex.mobile.ads.", "sg.bigo.ads.", "net.pubnative.", "com.pubmatic.sdk.",
        "com.ogury.", "com.mobilefuse.", "com.my.target.", "com.startapp.", "net.kidoz.",
        "com.smaato.", "com.tapjoy.", "com.hyprmx.", "com.digitalturbine.",
    };
}
