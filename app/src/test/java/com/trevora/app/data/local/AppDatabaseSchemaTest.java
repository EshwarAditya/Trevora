package com.trevora.app.data.local;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.Test;

import java.io.File;
import java.io.FileReader;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Unit test validating Room's exported schema JSON file under app/schemas/.
 * Catches schema mismatches at build-time rather than runtime crash on real devices.
 */
public class AppDatabaseSchemaTest {

    @Test
    public void testExportedSchemaVersion17ExistsAndValid() throws Exception {
        File schemaFile = new File("schemas/com.trevora.app.data.local.AppDatabase/17.json");
        if (!schemaFile.exists()) {
            schemaFile = new File("app/schemas/com.trevora.app.data.local.AppDatabase/17.json");
        }
        assertTrue("Exported Room schema file 17.json must exist under schemas/", schemaFile.exists());

        JsonObject schemaObj = JsonParser.parseReader(new FileReader(schemaFile)).getAsJsonObject();
        assertNotNull("Schema JSON must be valid", schemaObj);

        JsonObject databaseObj = schemaObj.getAsJsonObject("database");
        assertEquals("Database schema version must be 17", 17, databaseObj.get("version").getAsInt());

        JsonArray entitiesArray = databaseObj.getAsJsonArray("entities");
        assertEquals("All 13 entities must be exported in schema version 17", 13, entitiesArray.size());

        Set<String> tableNames = new HashSet<>();
        for (JsonElement element : entitiesArray) {
            JsonObject entity = element.getAsJsonObject();
            tableNames.add(entity.get("tableName").getAsString());
        }

        String[] expectedTables = {
                "users",
                "trips",
                "routes",
                "trip_timeline",
                "trip_expenses",
                "packing_checklist",
                "user_vehicles",
                "favorite_places",
                "sos_alerts",
                "emergency_contacts",
                "notification_history",
                "tourist_alert_settings",
                "nearby_alerts"
        };

        for (String expected : expectedTables) {
            assertTrue("Table " + expected + " must be present in exported schema", tableNames.contains(expected));
        }
    }
}
