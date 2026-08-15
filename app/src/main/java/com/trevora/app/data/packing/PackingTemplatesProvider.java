package com.trevora.app.data.packing;

import com.trevora.app.data.local.entity.PackingItemEntity;

import java.util.ArrayList;
import java.util.List;

/**
 * Provider class furnishing predefined packing checklist templates
 * and smart duration-based auto-suggestions.
 */
public class PackingTemplatesProvider {

    public static List<PackingItemEntity> getTemplateItems(String tripId, String userId, String templateType) {
        List<PackingItemEntity> list = new ArrayList<>();
        if (templateType == null) return list;

        switch (templateType) {
            case PackingItemEntity.TEMPLATE_ROAD_TRIP:
                list.add(create(tripId, userId, "Driving License & Vehicle RC", PackingItemEntity.CAT_DOCUMENTS, PackingItemEntity.PRIORITY_HIGH, templateType));
                list.add(create(tripId, userId, "Fastag & Toll Pass", PackingItemEntity.CAT_DOCUMENTS, PackingItemEntity.PRIORITY_HIGH, templateType));
                list.add(create(tripId, userId, "Car Fast Charger & Mount", PackingItemEntity.CAT_ELECTRONICS, PackingItemEntity.PRIORITY_HIGH, templateType));
                list.add(create(tripId, userId, "Emergency Car Toolkit & Spare Tire", PackingItemEntity.CAT_GEAR, PackingItemEntity.PRIORITY_HIGH, templateType));
                list.add(create(tripId, userId, "First Aid & Car Sick Medicines", PackingItemEntity.CAT_MEDICAL, PackingItemEntity.PRIORITY_HIGH, templateType));
                list.add(create(tripId, userId, "Roadtrip Snacks & Water Bottle", PackingItemEntity.CAT_ESSENTIALS, PackingItemEntity.PRIORITY_MEDIUM, templateType));
                list.add(create(tripId, userId, "Polarized Sunglasses", PackingItemEntity.CAT_ESSENTIALS, PackingItemEntity.PRIORITY_LOW, templateType));
                break;

            case PackingItemEntity.TEMPLATE_BIKE_TRIP:
                list.add(create(tripId, userId, "Full-face Helmet & Riding Jacket", PackingItemEntity.CAT_GEAR, PackingItemEntity.PRIORITY_HIGH, templateType));
                list.add(create(tripId, userId, "Riding Gloves & Boots", PackingItemEntity.CAT_GEAR, PackingItemEntity.PRIORITY_HIGH, templateType));
                list.add(create(tripId, userId, "Chain Lube & Puncture Repair Kit", PackingItemEntity.CAT_GEAR, PackingItemEntity.PRIORITY_HIGH, templateType));
                list.add(create(tripId, userId, "Hydration Pack / Water Bladder", PackingItemEntity.CAT_ESSENTIALS, PackingItemEntity.PRIORITY_HIGH, templateType));
                list.add(create(tripId, userId, "Action Camera & Bike Mount", PackingItemEntity.CAT_ELECTRONICS, PackingItemEntity.PRIORITY_MEDIUM, templateType));
                list.add(create(tripId, userId, "Bungee Cords & Saddle Bags", PackingItemEntity.CAT_GEAR, PackingItemEntity.PRIORITY_MEDIUM, templateType));
                list.add(create(tripId, userId, "Thermal Windproof Layer", PackingItemEntity.CAT_CLOTHING, PackingItemEntity.PRIORITY_MEDIUM, templateType));
                break;

            case PackingItemEntity.TEMPLATE_FAMILY_TRIP:
                list.add(create(tripId, userId, "Government IDs for all family members", PackingItemEntity.CAT_DOCUMENTS, PackingItemEntity.PRIORITY_HIGH, templateType));
                list.add(create(tripId, userId, "Kids Medicine Kit & Band-Aids", PackingItemEntity.CAT_MEDICAL, PackingItemEntity.PRIORITY_HIGH, templateType));
                list.add(create(tripId, userId, "Wet Wipes & Hand Sanitizer", PackingItemEntity.CAT_ESSENTIALS, PackingItemEntity.PRIORITY_HIGH, templateType));
                list.add(create(tripId, userId, "Extra Change of Clothing", PackingItemEntity.CAT_CLOTHING, PackingItemEntity.PRIORITY_MEDIUM, templateType));
                list.add(create(tripId, userId, "Family Travel Snacks & Juice", PackingItemEntity.CAT_ESSENTIALS, PackingItemEntity.PRIORITY_MEDIUM, templateType));
                list.add(create(tripId, userId, "Multi-port Charging Station", PackingItemEntity.CAT_ELECTRONICS, PackingItemEntity.PRIORITY_MEDIUM, templateType));
                list.add(create(tripId, userId, "Travel Games / Entertainment", PackingItemEntity.CAT_MISC, PackingItemEntity.PRIORITY_LOW, templateType));
                break;

            case PackingItemEntity.TEMPLATE_SOLO_TRIP:
                list.add(create(tripId, userId, "Emergency Contact Card & Copy ID", PackingItemEntity.CAT_DOCUMENTS, PackingItemEntity.PRIORITY_HIGH, templateType));
                list.add(create(tripId, userId, "Compact Power Bank 20000mAh", PackingItemEntity.CAT_ELECTRONICS, PackingItemEntity.PRIORITY_HIGH, templateType));
                list.add(create(tripId, userId, "Noise Cancelling Earbuds", PackingItemEntity.CAT_ELECTRONICS, PackingItemEntity.PRIORITY_MEDIUM, templateType));
                list.add(create(tripId, userId, "Lightweight Backpack & Cover", PackingItemEntity.CAT_GEAR, PackingItemEntity.PRIORITY_HIGH, templateType));
                list.add(create(tripId, userId, "Travel Journal & Pen", PackingItemEntity.CAT_MISC, PackingItemEntity.PRIORITY_LOW, templateType));
                list.add(create(tripId, userId, "Quick-dry Microfiber Towel", PackingItemEntity.CAT_CLOTHING, PackingItemEntity.PRIORITY_MEDIUM, templateType));
                break;

            case PackingItemEntity.TEMPLATE_ADVENTURE:
                list.add(create(tripId, userId, "Trekking Shoes & Extra Socks", PackingItemEntity.CAT_GEAR, PackingItemEntity.PRIORITY_HIGH, templateType));
                list.add(create(tripId, userId, "Waterproof Rain Poncho", PackingItemEntity.CAT_CLOTHING, PackingItemEntity.PRIORITY_HIGH, templateType));
                list.add(create(tripId, userId, "Swiss Army Knife / Multi-tool", PackingItemEntity.CAT_GEAR, PackingItemEntity.PRIORITY_HIGH, templateType));
                list.add(create(tripId, userId, "Headlamp & Spare Batteries", PackingItemEntity.CAT_ELECTRONICS, PackingItemEntity.PRIORITY_HIGH, templateType));
                list.add(create(tripId, userId, "Insect & Mosquito Repellent", PackingItemEntity.CAT_MEDICAL, PackingItemEntity.PRIORITY_MEDIUM, templateType));
                list.add(create(tripId, userId, "Insulated Thermal Flask", PackingItemEntity.CAT_ESSENTIALS, PackingItemEntity.PRIORITY_MEDIUM, templateType));
                list.add(create(tripId, userId, "High-Energy Protein Bars", PackingItemEntity.CAT_ESSENTIALS, PackingItemEntity.PRIORITY_HIGH, templateType));
                break;

            case PackingItemEntity.TEMPLATE_CAMPING:
                list.add(create(tripId, userId, "Waterproof Camping Tent & Pegs", PackingItemEntity.CAT_GEAR, PackingItemEntity.PRIORITY_HIGH, templateType));
                list.add(create(tripId, userId, "Sleeping Bag & Mat", PackingItemEntity.CAT_GEAR, PackingItemEntity.PRIORITY_HIGH, templateType));
                list.add(create(tripId, userId, "Portable Gas Stove & Matchbox", PackingItemEntity.CAT_GEAR, PackingItemEntity.PRIORITY_HIGH, templateType));
                list.add(create(tripId, userId, "Camp Lantern & Torch", PackingItemEntity.CAT_ELECTRONICS, PackingItemEntity.PRIORITY_HIGH, templateType));
                list.add(create(tripId, userId, "Water Purification Tablets", PackingItemEntity.CAT_MEDICAL, PackingItemEntity.PRIORITY_HIGH, templateType));
                list.add(create(tripId, userId, "Trash Bags & Biodegradable Soap", PackingItemEntity.CAT_ESSENTIALS, PackingItemEntity.PRIORITY_MEDIUM, templateType));
                break;

            case PackingItemEntity.TEMPLATE_PILGRIMAGE:
                list.add(create(tripId, userId, "Traditional / Temple Attire", PackingItemEntity.CAT_CLOTHING, PackingItemEntity.PRIORITY_HIGH, templateType));
                list.add(create(tripId, userId, "Prayer Beads / Devotional Book", PackingItemEntity.CAT_MISC, PackingItemEntity.PRIORITY_HIGH, templateType));
                list.add(create(tripId, userId, "Comfortable Walking Sandals", PackingItemEntity.CAT_CLOTHING, PackingItemEntity.PRIORITY_HIGH, templateType));
                list.add(create(tripId, userId, "Sacred Water / Offering Pouch", PackingItemEntity.CAT_ESSENTIALS, PackingItemEntity.PRIORITY_MEDIUM, templateType));
                list.add(create(tripId, userId, "Daily Medicine Pouch", PackingItemEntity.CAT_MEDICAL, PackingItemEntity.PRIORITY_HIGH, templateType));
                list.add(create(tripId, userId, "Donation Cash / Currency Pouch", PackingItemEntity.CAT_DOCUMENTS, PackingItemEntity.PRIORITY_HIGH, templateType));
                break;

            default:
                break;
        }

        return list;
    }

    public static List<PackingItemEntity> getSmartDurationSuggestions(String tripId, String userId, long durationMs) {
        List<PackingItemEntity> list = new ArrayList<>();
        long days = Math.max(1, durationMs / (1000L * 60L * 60L * 24L));

        if (days <= 2) {
            // Short Trip (1-2 Days)
            PackingItemEntity item1 = create(tripId, userId, "2 Pairs Change of Clothes (Short Trip)", PackingItemEntity.CAT_CLOTHING, PackingItemEntity.PRIORITY_HIGH, "Smart Duration");
            item1.isAutoSuggested = true;
            list.add(item1);

            PackingItemEntity item2 = create(tripId, userId, "Compact Toiletry Kit", PackingItemEntity.CAT_ESSENTIALS, PackingItemEntity.PRIORITY_HIGH, "Smart Duration");
            item2.isAutoSuggested = true;
            list.add(item2);

            PackingItemEntity item3 = create(tripId, userId, "Mobile Charger & Cable", PackingItemEntity.CAT_ELECTRONICS, PackingItemEntity.PRIORITY_HIGH, "Smart Duration");
            item3.isAutoSuggested = true;
            list.add(item3);

        } else if (days <= 5) {
            // Medium Trip (3-5 Days)
            PackingItemEntity item1 = create(tripId, userId, "4-5 Pairs Clothes & Innerwear", PackingItemEntity.CAT_CLOTHING, PackingItemEntity.PRIORITY_HIGH, "Smart Duration");
            item1.isAutoSuggested = true;
            list.add(item1);

            PackingItemEntity item2 = create(tripId, userId, "Laundry Bag for Used Clothes", PackingItemEntity.CAT_ESSENTIALS, PackingItemEntity.PRIORITY_MEDIUM, "Smart Duration");
            item2.isAutoSuggested = true;
            list.add(item2);

            PackingItemEntity item3 = create(tripId, userId, "Full Grooming & Shaving/Skincare Kit", PackingItemEntity.CAT_ESSENTIALS, PackingItemEntity.PRIORITY_HIGH, "Smart Duration");
            item3.isAutoSuggested = true;
            list.add(item3);

            PackingItemEntity item4 = create(tripId, userId, "Secondary Footwear / Slippers", PackingItemEntity.CAT_CLOTHING, PackingItemEntity.PRIORITY_MEDIUM, "Smart Duration");
            item4.isAutoSuggested = true;
            list.add(item4);

        } else {
            // Long Trip (6+ Days)
            PackingItemEntity item1 = create(tripId, userId, "7+ Sets Clothing & Weather Outerwear", PackingItemEntity.CAT_CLOTHING, PackingItemEntity.PRIORITY_HIGH, "Smart Duration");
            item1.isAutoSuggested = true;
            list.add(item1);

            PackingItemEntity item2 = create(tripId, userId, "Comprehensive Medicine & First Aid Pouch", PackingItemEntity.CAT_MEDICAL, PackingItemEntity.PRIORITY_HIGH, "Smart Duration");
            item2.isAutoSuggested = true;
            list.add(item2);

            PackingItemEntity item3 = create(tripId, userId, "Universal Travel Adapter & Surge Protector", PackingItemEntity.CAT_ELECTRONICS, PackingItemEntity.PRIORITY_HIGH, "Smart Duration");
            item3.isAutoSuggested = true;
            list.add(item3);

            PackingItemEntity item4 = create(tripId, userId, "Travel Washing Detergent / Soap Sheets", PackingItemEntity.CAT_ESSENTIALS, PackingItemEntity.PRIORITY_MEDIUM, "Smart Duration");
            item4.isAutoSuggested = true;
            list.add(item4);
        }

        return list;
    }

    private static PackingItemEntity create(String tripId, String userId, String title, String category, String priority, String templateType) {
        return new PackingItemEntity(tripId, userId, title, category, priority, templateType);
    }
}
