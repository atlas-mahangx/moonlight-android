package com.limelight.computers;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import com.limelight.TestLogSuppressor;
import com.limelight.nvstream.http.ComputerDetails;

import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

@Config(sdk = {33}, shadows = {com.limelight.shadows.ShadowMoonBridge.class, com.limelight.shadows.ShadowGameManager.class})
@RunWith(RobolectricTestRunner.class)
public class ComputerDatabaseManagerManualAddressTest {
    private ComputerDatabaseManager dbManager;

    @BeforeClass
    public static void suppressLogs() {
        TestLogSuppressor.install();
    }

    @Before
    public void setUp() {
        Context context = ApplicationProvider.getApplicationContext();
        dbManager = new ComputerDatabaseManager(context);
    }

    @After
    public void tearDown() {
        if (dbManager != null) {
            dbManager.close();
        }
    }

    @Test
    public void setUpdateAndClearManualAddressPersistsInDatabase() {
        String uuid = UUID.randomUUID().toString();
        ComputerDetails details = new ComputerDetails();
        details.uuid = uuid;
        details.name = "Gaming-PC";
        details.localAddress = new ComputerDetails.AddressTuple("192.168.1.50", 47989);
        details.remoteAddress = new ComputerDetails.AddressTuple("198.51.100.20", 47989);
        details.manualAddress = new ComputerDetails.AddressTuple("203.0.113.42", 47989);

        dbManager.updateComputer(details);

        ComputerDetails loaded = dbManager.getComputerByUUID(uuid);
        assertNotNull(loaded);
        assertEquals(new ComputerDetails.AddressTuple("203.0.113.42", 47989), loaded.manualAddress);
        assertEquals(details.localAddress, loaded.localAddress);
        assertEquals(details.remoteAddress, loaded.remoteAddress);

        // Update manualAddress to hostname:port
        details.manualAddress = new ComputerDetails.AddressTuple("home.example.com", 48000);
        dbManager.updateComputer(details);

        loaded = dbManager.getComputerByUUID(uuid);
        assertNotNull(loaded);
        assertEquals(new ComputerDetails.AddressTuple("home.example.com", 48000), loaded.manualAddress);

        // Update manualAddress to IPv6:port
        details.manualAddress = new ComputerDetails.AddressTuple("2001:db8::1", 48001);
        dbManager.updateComputer(details);

        loaded = dbManager.getComputerByUUID(uuid);
        assertNotNull(loaded);
        assertEquals(new ComputerDetails.AddressTuple("2001:db8::1", 48001), loaded.manualAddress);

        // Clear manualAddress to null while keeping local/remote intact
        details.manualAddress = null;
        dbManager.updateComputer(details);

        loaded = dbManager.getComputerByUUID(uuid);
        assertNotNull(loaded);
        assertNull(loaded.manualAddress);
        assertEquals(details.localAddress, loaded.localAddress);
        assertEquals(details.remoteAddress, loaded.remoteAddress);
    }
}
