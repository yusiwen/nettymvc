package cn.yusiwen.nettymvc.codec;

import io.netty.util.internal.ObjectUtil;

/**
 * @author yusiwen
 */
public class Delimiter {
    /**
     * Value
     */
    private final byte[] value;
    /**
     * Strip or not
     */
    private final boolean strip;

    public Delimiter(byte[] value) {
        this(value, true);
    }

    public Delimiter(byte[] value, boolean strip) {
        ObjectUtil.checkNotNull(value, "value");
        if (value.length == 0) {
            throw new IllegalArgumentException("delimiter must not be empty");
        }
        this.value = value;
        this.strip = strip;
    }

    public byte[] getValue() {
        return value;
    }

    public boolean isStrip() {
        return strip;
    }
}
