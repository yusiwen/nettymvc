package cn.yusiwen.nettymvc.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;

import cn.yusiwen.nettymvc.core.annotation.Mapping;
import cn.yusiwen.nettymvc.model.MyMessage;

class HandlerMappingTest {

    static class ExposedMapping extends AbstractHandlerMapping {

        void register(Object bean) {
            registerHandlers(bean);
        }
    }

    static class First {

        @Mapping(types = 1, desc = "first")
        public MyMessage handle(MyMessage request) {
            return request;
        }
    }

    static class Second {

        @Mapping(types = 1, desc = "second")
        public MyMessage handle(MyMessage request) {
            return request;
        }
    }

    @Test
    void duplicateMessageTypesKeepTheFirstHandler() {
        ExposedMapping mapping = new ExposedMapping();
        mapping.register(new First());
        mapping.register(new Second());

        assertNotNull(mapping.getHandler(1));
        assertEquals("first", mapping.getHandler(1).getDesc(),
                "a duplicate type must not silently replace the registered handler");
    }
}
