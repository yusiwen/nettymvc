package cn.yusiwen.nettymvc.util;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class VirtualListTest {

    @Test
    void toArrayReturnsOnlyTheVisibleElements() {
        VirtualList<String> list = new VirtualList<>(new String[] {"a", "b", "c", "d"}, 2);

        assertArrayEquals(new String[] {"a", "b"}, list.toArray());
        assertEquals(2, list.toArray().length);
    }

    @Test
    void typedToArrayReturnsOnlyTheVisibleElements() {
        VirtualList<String> list = new VirtualList<>(new String[] {"a", "b", "c", "d"}, 2);

        assertArrayEquals(new String[] {"a", "b"}, list.toArray(new String[0]));
        assertArrayEquals(new String[] {"a", "b", null, null}, list.toArray(new String[4]));
    }

    @Test
    void getOutsideTheVisibleRangeThrows() {
        VirtualList<String> list = new VirtualList<>(new String[] {"a", "b", "c"}, 2);

        assertThrows(IndexOutOfBoundsException.class, () -> list.get(2));
        assertThrows(IndexOutOfBoundsException.class, () -> list.get(-1));
        assertEquals("b", list.get(1));
    }

    @Test
    void rejectsALengthLargerThanTheBackingArray() {
        String[] array = {"a", "b"};

        assertThrows(IllegalArgumentException.class, () -> new VirtualList<>(array, 3));
        assertThrows(IllegalArgumentException.class, () -> new VirtualList<>(array, -1));
    }
}
