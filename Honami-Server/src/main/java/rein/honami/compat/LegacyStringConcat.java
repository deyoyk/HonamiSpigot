package rein.honami.compat;

/**
 * Runtime target for translated Java 9+ {@code invokedynamic} string
 * concatenation. The recipe characters are the same as
 * {@code java.lang.invoke.StringConcatFactory}: {@code \u0001} is an argument
 * and {@code \u0002} is a bootstrap constant.
 */
public final class LegacyStringConcat {

    private LegacyStringConcat() {
    }

    public static String concat(Object[] arguments, String recipe, Object[] constants) {
        StringBuilder builder = new StringBuilder();
        int argumentIndex = 0;
        int constantIndex = 0;

        for (int i = 0; i < recipe.length(); i++) {
            char character = recipe.charAt(i);
            if (character == '\u0001') {
                builder.append(String.valueOf(arguments[argumentIndex++]));
            } else if (character == '\u0002') {
                builder.append(String.valueOf(constants[constantIndex++]));
            } else {
                builder.append(character);
            }
        }

        return builder.toString();
    }
}
