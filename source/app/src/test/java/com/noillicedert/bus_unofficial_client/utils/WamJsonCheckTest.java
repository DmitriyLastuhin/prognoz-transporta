package com.noillicedert.bus_unofficial_client.utils;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class WamJsonCheckTest {

    @Test
    public void rejectsEmptyAndMalformedInput() {
        assertFalse(WamJsonCheck.shape(null));
        assertFalse(WamJsonCheck.shape("   "));
        assertFalse(WamJsonCheck.shape("plain text"));
        assertFalse(WamJsonCheck.useful(null));
        assertFalse(WamJsonCheck.useful("[]"));
        assertFalse(WamJsonCheck.useful("{}"));
    }

    @Test
    public void detectsJsonContainers() {
        assertTrue(WamJsonCheck.shape("[{\"id\":1}]"));
        assertTrue(WamJsonCheck.shape("  {\"stops\": []}"));
        assertFalse(WamJsonCheck.shape("http://example.test"));
    }

    @Test
    public void rejectsKnownEmptyResponses() {
        assertFalse(WamJsonCheck.useful("{\"anims\":[]}"));
        assertFalse(WamJsonCheck.useful("{\"maxk\":12,\"anims\":[]}"));
        assertTrue(WamJsonCheck.useful("{\"maxk\":12,\"anims\":[1]}"));
        assertTrue(WamJsonCheck.useful("[{\"id\":1}]"));
    }
}
