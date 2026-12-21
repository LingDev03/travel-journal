package com.traveljournal.destination;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class DestinationPlaces {
    private static final Pattern WARD = Pattern.compile("(?i)(Phường|Xã|Thị trấn)\\s+[^,]+");
    private static final Set<String> NOT_DISH = Set.of("sống ảo", "shop online", "karaoke", "khách sạn", "tán gẫu");

    private DestinationPlaces() {}

    public static String wardFromAddress(String address) {
        if (address == null || address.isBlank()) return null;
        Matcher matcher = WARD.matcher(address);
        String ward = null;
        while (matcher.find()) ward = matcher.group().trim().replaceAll("\\s+", " ");
        if (ward == null) return null;
        if (ward.regionMatches(true, 0, "Phường", 0, 6)) return "Phường" + ward.substring(6);
        if (ward.regionMatches(true, 0, "Thị trấn", 0, 8)) return "Thị trấn" + ward.substring(8);
        if (ward.regionMatches(true, 0, "Xã", 0, 2)) return "Xã" + ward.substring(2);
        return ward;
    }

    public static List<String> dishes(Destination destination) {
        if (destination == null || !"FOOD".equals(destination.getCategory())) return List.of();
        LinkedHashSet<String> dishes = new LinkedHashSet<>();
        for (String tag : destination.getTags()) addDish(dishes, tag);
        if (destination.getRecommendedMenu() != null) {
            for (String item : destination.getRecommendedMenu().split("[,;]")) addDish(dishes, item);
        }
        return List.copyOf(dishes);
    }

    private static void addDish(Set<String> dishes, String value) {
        if (value == null) return;
        String dish = value.trim().replaceAll("\\s+", " ");
        if (dish.isEmpty() || NOT_DISH.contains(dish.toLowerCase(Locale.ROOT))) return;
        if (dish.matches("[a-z0-9_]+")) return;
        dishes.add(dish);
    }
}
