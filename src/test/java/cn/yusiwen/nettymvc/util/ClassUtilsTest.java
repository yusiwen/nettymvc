package cn.yusiwen.nettymvc.util;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ClassUtilsTest {

    @Test
    void aJarEntryMustBeInsideThePackageBoundary() {
        assertTrue(ClassUtils.isInPackage("com/foo/A.class", "com/foo"));
        assertTrue(ClassUtils.isInPackage("com/foo/bar/B.class", "com/foo"));
        assertFalse(ClassUtils.isInPackage("com/foobar/B.class", "com/foo"));
        assertFalse(ClassUtils.isInPackage("com/foo", "com/foo"));
    }
}
