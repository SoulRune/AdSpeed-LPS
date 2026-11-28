package com.soulrune.adspeed.core;

import java.lang.reflect.Member;

/** Framework-neutral hook API, implemented by each flavor (classic Xposed / libxposed). */
public interface HookApi {

    /** One intercepted call. */
    final class Call {
        public final Member method;
        public final Object thisObject;
        public final Object[] args;
        Object result;
        Throwable throwable;
        boolean returnEarly;

        public Call(Member method, Object thisObject, Object[] args) {
            this.method = method;
            this.thisObject = thisObject;
            this.args = args;
        }

        /** before(): skip the original and return value. after(): replace the result. */
        public void setResult(Object value) {
            result = value;
            throwable = null;
            returnEarly = true;
        }

        public Object getResult() { return result; }
        public Throwable getThrowable() { return throwable; }
        public boolean isReturnEarly() { return returnEarly; }

        /** Set by the adapters between before() and after(). */
        public void setOriginalOutcome(Object value, Throwable t) {
            result = value;
            throwable = t;
            returnEarly = false;
        }
    }

    abstract class Callback {
        public void before(Call call) throws Throwable {}
        public void after(Call call) throws Throwable {}
    }

    /** Hooks a method or constructor; failures are logged, never thrown. */
    void hook(Member member, Callback callback);

    void log(String message);

    void log(String message, Throwable t);
}
