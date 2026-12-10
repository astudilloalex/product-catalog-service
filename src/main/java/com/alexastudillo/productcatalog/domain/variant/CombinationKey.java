package com.alexastudillo.productcatalog.domain.variant;

import com.alexastudillo.productcatalog.domain.DomainViolation;
import com.alexastudillo.productcatalog.domain.attribute.AttributeValue;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;

public final class CombinationKey {
    private CombinationKey() {}
    public static String compute(VariantDetails details,Map<UUID,AttributeValue> axes) {
        try {
            var digest=MessageDigest.getInstance("SHA-256");
            append(digest,"PCV1");append(digest,details.unitOfMeasureCode());
            append(digest,details.contentQuantity()==null?"0":"1");
            if (details.contentQuantity()!=null) {
                append(digest,details.contentQuantity().stripTrailingZeros().toPlainString());
                append(digest,details.contentUnitOfMeasureCode());
            }
            append(digest,Integer.toString(axes.size()));
            axes.entrySet().stream().sorted(Map.Entry.comparingByKey(Comparator.comparing(UUID::toString)))
                    .forEach(entry -> appendAxis(digest,entry));
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException error) { throw new IllegalStateException("SHA-256 unavailable",error); }
    }
    private static void appendAxis(MessageDigest digest,Map.Entry<UUID,AttributeValue> axis) {
        var value=axis.getValue();
        if (value==null || value instanceof AttributeValue.MultiSelect) throw DomainViolation.invalid("INVALID_AXIS_VALUE");
        append(digest,axis.getKey().toString());append(digest,value.type().name());
        append(digest,value instanceof AttributeValue.DecimalValue decimal
                ? decimal.value().stripTrailingZeros().toPlainString() : value.wireValue().toString());
    }
    private static void append(MessageDigest digest,String value) {
        byte[] bytes=value.getBytes(StandardCharsets.UTF_8);
        digest.update(ByteBuffer.allocate(4).putInt(bytes.length).array());digest.update(bytes);
    }
}
