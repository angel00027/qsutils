package org.qs.qsutils.craft;

public class CraftRequirement {

    private final String description;
    private final String placeholder;
    private final String operator;
    private final String value;
    private final String raw;

    public CraftRequirement(String description, String placeholder,
                            String operator, String value, String raw) {
        this.description = description;
        this.placeholder = placeholder;
        this.operator = operator;
        this.value = value;
        this.raw = raw;
    }

    public static CraftRequirement parse(String input) {
        if (input == null) return null;
        String s = input.trim();
        if (s.isEmpty()) return null;

        String description = null;
        String condition = s;

        int bar = s.indexOf('|');
        if (bar >= 0) {
            description = s.substring(0, bar).trim();
            condition = s.substring(bar + 1).trim();
            if (description.isEmpty()) description = null;
        }

        String[] operators = {">=", "<=", "!=", "==", ">", "<", "="};
        for (String op : operators) {
            int idx = condition.indexOf(op);
            if (idx > 0) {
                String ph = condition.substring(0, idx).trim();
                String val = condition.substring(idx + op.length()).trim();
                if (ph.isEmpty() || val.isEmpty()) return null;
                return new CraftRequirement(description, ph, op, val, s);
            }
        }

        // Sin operador: se interpreta como condicion de verdadero/falso o texto no vacio.
        //   %placeholder%                        -> debe devolver true / 1 / "si" / texto no vacio
        //   %placeholder% != false               -> tambien se puede escribir con operador
        if (description == null && condition.isEmpty()) return null;
        return new CraftRequirement(description, condition, "truthy", "", s);
    }

    public String getDescription() {
        return description;
    }

    public String getPlaceholder() {
        return placeholder;
    }

    public String getOperator() {
        return operator;
    }

    public String getValue() {
        return value;
    }

    public String getRaw() {
        return raw;
    }
}
