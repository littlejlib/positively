package littlejlib.positively.py;

import module java.base;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;

/** One value from a streaming parser (JSON or TOML) as plain Java objects, keys in document order, the last duplicate winning. */
public final class Tree {

    private Tree() { }

    public static Object read(JsonParser p) throws IOException {
        return switch (p.currentToken()) {
            case START_OBJECT -> {
                var m = new LinkedHashMap<String, Object>();
                while (p.nextToken() == JsonToken.FIELD_NAME) {
                    var key = p.currentName();
                    p.nextToken();
                    m.put(key, read(p));
                }
                yield m;
            }
            case START_ARRAY -> {
                var l = new ArrayList<Object>();
                while (p.nextToken() != JsonToken.END_ARRAY) l.add(read(p));
                yield l;
            }
            case VALUE_STRING -> p.getText();
            case VALUE_NUMBER_INT -> p.getNumberType() == JsonParser.NumberType.BIG_INTEGER ? p.getBigIntegerValue() : (Object) p.getLongValue();
            case VALUE_NUMBER_FLOAT -> p.getDoubleValue();
            case VALUE_TRUE -> true;
            case VALUE_FALSE -> false;
            case VALUE_NULL -> null;
            case VALUE_EMBEDDED_OBJECT -> String.valueOf(p.getEmbeddedObject());
            default -> throw new IOException("unexpected " + p.currentToken());
        };
    }
}
