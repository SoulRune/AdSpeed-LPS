package com.soulrune.adspeed.core;

import java.util.Locale;

/**
 * Injected page script (same as webSpeedJS() in the iOS tweak):
 *   speedVideo      keep every <video>.playbackRate at R
 *   compressTimers  divide setTimeout/setInterval delays by R
 *   accelClock      run Date.now()/performance.now() R times faster
 * Timer/clock layers pause while a <video> is present or the page is hidden (off-screen or
 * preloaded web view). The guard makes repeated injection
 * into the same document a no-op.
 */
public final class WebSpeed {
    private WebSpeed() {}

    public static String script(float rate, boolean speedVideo, boolean compressTimers, boolean accelClock) {
        StringBuilder js = new StringBuilder(1600);
        js.append("(function(){if(window.__aspInstalled)return;window.__aspInstalled=1;")
          .append("var R=").append(String.format(Locale.US, "%.1f", rate)).append(";if(R<1)R=1;")
          .append("var oST=window.setTimeout,oSI=window.setInterval,oDN=Date.now;var fast=true;")
          .append("function on(){return fast&&!document.hidden;}");

        if (compressTimers) {
            js.append("window.setTimeout=function(f,t){return oST.apply(this,[f,on()?(t||0)/R:(t||0)].concat([].slice.call(arguments,2)));};")
              .append("window.setInterval=function(f,t){return oSI.apply(this,[f,on()?(t||0)/R:(t||0)].concat([].slice.call(arguments,2)));};");
        }
        if (accelClock) {
            js.append("try{var _l=oDN(),_v=oDN();Date.now=function(){var n=oDN();_v+=(on()?(n-_l)*R:(n-_l));_l=n;return Math.round(_v);};}catch(e){}")
              .append("try{if(window.performance&&performance.now){var _opn=performance.now.bind(performance),_pl=_opn(),_pv=_opn();")
              .append("performance.now=function(){var n=_opn();_pv+=(on()?(n-_pl)*R:(n-_pl));_pl=n;return _pv;};}}catch(e){}");
        }
        if ((compressTimers || accelClock) && speedVideo) {
            js.append("oSI(function(){if(document.getElementsByTagName('video').length)fast=false;},400);");
        }
        if (speedVideo) {
            // Hidden page (preloaded or covered ad): back to 1x so it doesn't race ahead unseen.
            js.append("function setR(x,r){try{if(x.playbackRate!==r)x.playbackRate=r;}catch(e){}}")
              .append("function bv(){var h=document.hidden;var v=document.getElementsByTagName('video');for(var i=0;i<v.length;i++){var x=v[i];")
              .append("if(h){if(x.__asp&&x.playbackRate===R)setR(x,1);}else setR(x,R);")
              .append("if(!x.__asp){x.__asp=1;x.addEventListener('ratechange',function(){if(!document.hidden&&this.playbackRate<R)this.playbackRate=R;},true);}}}")
              .append("bv();oSI(bv,1000);document.addEventListener('play',bv,true);document.addEventListener('loadedmetadata',bv,true);")
              .append("document.addEventListener('visibilitychange',bv,true);");
        }
        js.append("})();");
        return js.toString();
    }
}
