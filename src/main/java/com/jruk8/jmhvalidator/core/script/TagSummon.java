package com.jruk8.jmhvalidator.core.script;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Mob-spawn tag for JMHScript: {@code <summon:loc,mob,data?>}.
 * The loc is a located list or bare coords (space or comma
 * separated, ~/^ relative); the mob is a type with an optional
 * appended JMH summon data group; the data is a native NBT blob
 * without braces. Quotes stay structural inside the mob group
 * and the blob, so no quote hygiene applies there.
 * Validation carve: evaluation stays engine-side.
 */
public final class TagSummon {

    private TagSummon() {
    }

    /**
     * Edit-time arity for the summon tag: top-level split, quote
     * hygiene on the loc only, plus the mob and blob shape.
     * Mirrors the runtime warns.
     */
    public static Optional<String> opError(String name, String args) {
        if (args == null || args.isBlank()) {
            return Optional.of("Tag <summon> needs 2 or 3 args like "
                    + "<summon:loc,mob,data?>.");
        }
        List<String> parts = TagLists.splitTopLevel(args);
        String mob;
        if (parts.size() == 2 || parts.size() == 3) {
            if (TagHeads.parsePickItem(parts.get(0)).isEmpty() && !parts.get(0).isBlank()) {
                return Optional.of("Tag <summon> mixes quotes.");
            }
            if (parts.get(0).isBlank()) {
                return Optional.of("Tag <summon> needs a loc like "
                        + "<summon:0 100 0,creeper>.");
            }
            mob = parts.get(1);
        } else if ((parts.size() == 4 || parts.size() == 5) && bareTriple(parts)) {
            mob = parts.get(3);
        } else {
            return Optional.of("Tag <summon> needs 2 or 3 args like "
                    + "<summon:loc,mob,data?>.");
        }
        String head = mobHead(mob);
        if (head.isBlank()) {
            return Optional.of("Tag <summon> needs a mob like <summon:loc,creeper>.");
        }
        if (mob.indexOf('[') >= 0 && !balancedGroup(mob.substring(mob.indexOf('[')))) {
            return Optional.of("Tag <summon> trailing summon data wants [...] pairs.");
        }
        return equipmentError(mob);
    }

    /** Equipment slots behind the summon equipment key, matched case-blind. */
    private static final Set<String> SLOTS = Set.of("head", "chest", "legs", "feet",
            "mainhand", "offhand");

    /**
     * Edit-time shape for the summon {@code equipment} key: a list of
     * [slot, item, chance] triples with enum slots, material or full
     * item payloads, and numeric chances. Literals only; values holding
     * nested tags or masked values abstain for runtime, and
     * non-equipment keys stay unchecked like every existing summon key.
     * Mirrors the runtime warns.
     */
    private static Optional<String> equipmentError(String mob) {
        String text = unquoted(mob.strip());
        int split = text.indexOf('[');
        if (split < 0) {
            return Optional.empty();
        }
        String group = text.substring(split).strip();
        if (!TagLists.isList(group)) {
            return Optional.empty();
        }
        for (String element : splitItems(group)) {
            if (!TagLists.isList(element)) {
                continue;
            }
            List<String> pair = splitItems(element);
            if (pair.size() != 2
                    || !"equipment".equalsIgnoreCase(unquoted(pair.get(0)).strip())) {
                continue;
            }
            Optional<String> valueError = equipmentValueError(pair.get(1));
            if (valueError.isPresent()) {
                return valueError;
            }
        }
        return Optional.empty();
    }

    /** One equipment value: a literal list of triples, else empty abstention. */
    private static Optional<String> equipmentValueError(String raw) {
        String value = unquoted(raw).strip();
        if (value.contains("<") || value.contains(">") || value.contains("?")) {
            return Optional.empty();
        }
        if (!TagLists.isList(value)) {
            return Optional.of("Tag <summon> equipment wants a list of "
                    + "[slot, item, chance] triples.");
        }
        for (String element : splitItems(value)) {
            Optional<String> tripleError = equipmentTripleError(element);
            if (tripleError.isPresent()) {
                return tripleError;
            }
        }
        return Optional.empty();
    }

    /** One triple: enum slot, then item, then numeric chance, in order. */
    private static Optional<String> equipmentTripleError(String element) {
        if (!TagLists.isList(element)) {
            return Optional.of("Tag <summon> equipment triples want [slot, item, chance].");
        }
        List<String> triple = splitItems(element);
        if (triple.size() != 3) {
            return Optional.of("Tag <summon> equipment triples want [slot, item, chance].");
        }
        String slot = unquoted(triple.get(0)).strip().toLowerCase(Locale.ROOT);
        if (!SLOTS.contains(slot)) {
            return Optional.of("Tag <summon> equipment slot wants head, chest, legs, feet, "
                    + "mainhand, or offhand.");
        }
        Optional<String> itemError = equipmentItemError(triple.get(1));
        if (itemError.isPresent()) {
            return itemError;
        }
        if (!finiteDouble(unquoted(triple.get(2)).strip())) {
            return Optional.of("Tag <summon> equipment chance wants a number.");
        }
        return Optional.empty();
    }

    /** One item position: a full payload list or a scalar with a group. */
    private static Optional<String> equipmentItemError(String raw) {
        String text = unquoted(raw).strip();
        if (TagLists.isList(text)) {
            return equipmentListItemError(text);
        }
        int split = text.indexOf('[');
        String material = (split < 0 ? text : text.substring(0, split)).strip();
        if (material.isBlank()) {
            return Optional.of("Tag <summon> equipment items want a material or "
                    + "[material, qty, ...].");
        }
        if (split < 0) {
            return Optional.empty();
        }
        String group = text.substring(split).strip();
        if (!TagLists.isList(group)) {
            return Optional.of("Tag <summon> equipment items want a material or "
                    + "[material, qty, ...].");
        }
        List<String> elements = splitItems(group);
        if (elements.stream().noneMatch(TagLists::isList)) {
            if (elements.size() != 2) {
                return Optional.of("Tag <summon> equipment items want a material or "
                        + "[material, qty, ...].");
            }
            return equipmentPairColorError(elements);
        }
        for (String element : elements) {
            if (!TagLists.isList(element)) {
                return Optional.of("Tag <summon> equipment items want a material or "
                        + "[material, qty, ...].");
            }
            List<String> pair = splitItems(element);
            if (pair.size() != 2) {
                return Optional.of("Tag <summon> equipment items want a material or "
                        + "[material, qty, ...].");
            }
            Optional<String> colorError = equipmentPairColorError(pair);
            if (colorError.isPresent()) {
                return colorError;
            }
        }
        return Optional.empty();
    }

    /**
     * One full payload: scalar material, whole positive qty, native
     * scalars or JMH pairs past it. Pair key validity stays runtime's
     * job; color values check here.
     */
    private static Optional<String> equipmentListItemError(String text) {
        List<String> items = splitItems(text);
        if (items.size() < 2 || TagLists.isList(items.get(0).strip())
                || unquoted(items.get(0)).strip().isBlank()) {
            return Optional.of("Tag <summon> equipment items want a material or "
                    + "[material, qty, ...].");
        }
        Optional<Integer> qty = wholeInt(unquoted(items.get(1)));
        if (qty.isEmpty() || qty.get() <= 0) {
            return Optional.of("Tag <summon> equipment items want a material or "
                    + "[material, qty, ...].");
        }
        for (int index = 2; index < items.size(); index++) {
            String extra = items.get(index);
            if (!TagLists.isList(extra)) {
                continue;
            }
            List<String> pair = splitItems(extra);
            if (pair.size() != 2) {
                return Optional.of("Tag <summon> equipment items want a material or "
                        + "[material, qty, ...].");
            }
            Optional<String> colorError = equipmentPairColorError(pair);
            if (colorError.isPresent()) {
                return colorError;
            }
        }
        return Optional.empty();
    }

    /** Hex rule for color-headed pairs; every other key stays runtime's job. */
    private static Optional<String> equipmentPairColorError(List<String> pair) {
        if (!"color".equalsIgnoreCase(unquoted(pair.get(0)).strip())) {
            return Optional.empty();
        }
        String value = pair.get(1);
        if (TagLists.isList(value.strip()) || !TagItemOps.validColorHex(unquoted(value))) {
            return Optional.of("Tag <summon> equipment color wants [color, hex] with 6 hex "
                    + "chars.");
        }
        return Optional.empty();
    }

    /** Whole int behind math evaluation, mirroring the engine qty rule. */
    private static Optional<Integer> wholeInt(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        try {
            Double number = TagMath.evaluate(raw.strip());
            if (number == null || number.isNaN() || number.isInfinite()
                    || number != Math.floor(number) || Math.abs(number) > Integer.MAX_VALUE) {
                return Optional.empty();
            }
            return Optional.of(number.intValue());
        } catch (TagMath.SyntaxException | TagMath.EvalException bad) {
            return Optional.empty();
        }
    }

    /** Quote-aware inner split: commas inside quotes never split. */
    private static List<String> splitItems(String text) {
        if (!TagLists.isList(text)) {
            return List.of();
        }
        String inner = text.strip();
        inner = inner.substring(1, inner.length() - 1);
        if (inner.isBlank()) {
            return List.of();
        }
        List<String> items = new ArrayList<>();
        for (String part : TagLists.splitTopLevel(inner)) {
            items.add(part.strip());
        }
        return items;
    }

    /** Strips one pair of surrounding single or double quotes. */
    private static String unquoted(String raw) {
        String text = raw.strip();
        if (text.length() >= 2 && ((text.startsWith("\"") && text.endsWith("\""))
                || (text.startsWith("'") && text.endsWith("'")))) {
            return text.substring(1, text.length() - 1);
        }
        return text;
    }

    /** True when the head three segments all read as coord components. */
    private static boolean bareTriple(List<String> parts) {
        return coordShaped(parts.get(0)) && coordShaped(parts.get(1))
                && coordShaped(parts.get(2));
    }

    /** True for an absolute double or a ~/^ offset component. */
    private static boolean coordShaped(String raw) {
        String text = raw.strip();
        if (text.isEmpty()) {
            return false;
        }
        if (text.startsWith("~") || text.startsWith("^")) {
            String tail = text.substring(1).strip();
            return tail.isEmpty() || finiteDouble(tail);
        }
        return finiteDouble(text);
    }

    /** True for a finite double literal. */
    private static boolean finiteDouble(String raw) {
        try {
            return Double.isFinite(Double.parseDouble(raw.strip()));
        } catch (NumberFormatException unparsable) {
            return false;
        }
    }

    /** Mob type before the appended group, unquoted. */
    private static String mobHead(String raw) {
        String text = raw.strip();
        if (text.length() >= 2 && ((text.startsWith("\"") && text.endsWith("\""))
                || (text.startsWith("'") && text.endsWith("'")))) {
            text = text.substring(1, text.length() - 1);
        }
        int split = text.indexOf('[');
        return (split < 0 ? text : text.substring(0, split)).strip();
    }

    /** Balanced brackets outside quotes. */
    private static boolean balancedGroup(String text) {
        int squares = 0;
        char quote = 0;
        for (int index = 0; index < text.length(); index++) {
            char letter = text.charAt(index);
            if (quote != 0) {
                if (letter == quote) {
                    quote = 0;
                }
                continue;
            }
            if (letter == '"' || letter == '\'') {
                quote = letter;
                continue;
            }
            if (letter == '[') {
                squares++;
            } else if (letter == ']') {
                squares--;
            }
            if (squares < 0) {
                return false;
            }
        }
        return quote == 0 && squares == 0;
    }
}
