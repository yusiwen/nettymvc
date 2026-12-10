package cn.yusiwen.nettymvc.core.handler;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;

import org.junit.jupiter.api.Test;

import cn.yusiwen.nettymvc.model.MyMessage;

class HandlerReturnTypeTest {

    static class Target {

        public void pureVoid(MyMessage request) {
        }

        public Void wrapperVoid(MyMessage request) {
            return null;
        }

        public MyMessage message(MyMessage request) {
            return request;
        }
    }

    private static AbstractHandler handler(String name) throws Exception {
        Method method = Target.class.getMethod(name, MyMessage.class);
        return new SimpleHandler(new Target(), method, name, false);
    }

    @Test
    void voidIncludesTheVoidWrapper() throws Exception {
        assertTrue(handler("pureVoid").isReturnVoid());
        assertTrue(handler("wrapperVoid").isReturnVoid());
        assertFalse(handler("message").isReturnVoid());
    }
}
