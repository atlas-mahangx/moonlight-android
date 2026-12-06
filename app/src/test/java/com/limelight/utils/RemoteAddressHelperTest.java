package com.limelight.utils;

import com.limelight.nvstream.http.ComputerDetails;
import com.limelight.nvstream.http.NvHTTP;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.fail;

public class RemoteAddressHelperTest {

    @Test
    public void parseValidIpv4AndHostnames() {
        ComputerDetails.AddressTuple ipv4 = RemoteAddressHelper.parse("203.0.113.10");
        assertEquals("203.0.113.10", ipv4.address);
        assertEquals(NvHTTP.DEFAULT_HTTP_PORT, ipv4.port);

        ComputerDetails.AddressTuple ipv4Port = RemoteAddressHelper.parse("203.0.113.10:48000");
        assertEquals("203.0.113.10", ipv4Port.address);
        assertEquals(48000, ipv4Port.port);

        ComputerDetails.AddressTuple host = RemoteAddressHelper.parse("my-pc.ddns.net");
        assertEquals("my-pc.ddns.net", host.address);
        assertEquals(NvHTTP.DEFAULT_HTTP_PORT, host.port);

        ComputerDetails.AddressTuple hostPort = RemoteAddressHelper.parse("  my-pc.ddns.net:47990  ");
        assertEquals("my-pc.ddns.net", hostPort.address);
        assertEquals(47990, hostPort.port);

        ComputerDetails.AddressTuple minPort = RemoteAddressHelper.parse("example.com:1");
        assertEquals(1, minPort.port);

        ComputerDetails.AddressTuple maxPort = RemoteAddressHelper.parse("example.com:65535");
        assertEquals(65535, maxPort.port);
    }

    @Test
    public void parseValidIpv6Forms() {
        ComputerDetails.AddressTuple bracketed = RemoteAddressHelper.parse("[2001:db8::1]");
        assertEquals("2001:db8::1", bracketed.address);
        assertEquals(NvHTTP.DEFAULT_HTTP_PORT, bracketed.port);

        ComputerDetails.AddressTuple bracketedPort = RemoteAddressHelper.parse("[2001:db8::1]:48000");
        assertEquals("2001:db8::1", bracketedPort.address);
        assertEquals(48000, bracketedPort.port);

        ComputerDetails.AddressTuple bare = RemoteAddressHelper.parse("2001:db8::1");
        assertEquals("2001:db8::1", bare.address);
        assertEquals(NvHTTP.DEFAULT_HTTP_PORT, bare.port);

        ComputerDetails.AddressTuple loopback = RemoteAddressHelper.parse("::1");
        assertEquals("::1", loopback.address);
        assertEquals(NvHTTP.DEFAULT_HTTP_PORT, loopback.port);

        ComputerDetails.AddressTuple ipv4Mapped = RemoteAddressHelper.parse("[::ffff:192.0.2.1]:47989");
        assertEquals("::ffff:192.0.2.1", ipv4Mapped.address);
        assertEquals(47989, ipv4Mapped.port);

        ComputerDetails.AddressTuple fullIpv6 = RemoteAddressHelper.parse("2001:0db8:0000:0000:0000:0000:0000:0001");
        assertEquals("2001:0db8:0000:0000:0000:0000:0000:0001", fullIpv6.address);
        assertEquals(NvHTTP.DEFAULT_HTTP_PORT, fullIpv6.port);
    }

    @Test
    public void parseOrNullHandlesBlankAndNull() {
        assertNull(RemoteAddressHelper.parseOrNull(null));
        assertNull(RemoteAddressHelper.parseOrNull(""));
        assertNull(RemoteAddressHelper.parseOrNull("   \t\r\n  "));

        ComputerDetails.AddressTuple parsed = RemoteAddressHelper.parseOrNull("203.0.113.10:47989");
        assertEquals("203.0.113.10", parsed.address);
        assertEquals(47989, parsed.port);

        try {
            RemoteAddressHelper.parseOrNull("\u0000");
            fail("Expected IllegalArgumentException for NUL-only input");
        } catch (IllegalArgumentException expected) {
            // expected
        }
    }

    @Test
    public void parseRejectsInvalidInputs() {
        StringBuilder veryLongHost = new StringBuilder(10000);
        for (int i = 0; i < 10000; i++) {
            veryLongHost.append('a');
        }

        String[] invalidInputs = new String[] {
            null,
            "",
            "   ",
            ":47989",
            "host:",
            "host:0",
            "host:-1",
            "host:65536",
            "host:999999",
            "host:abc",
            "1.2.3.4:080",
            "1.2.3.4:00080",
            "1.2.3.4:047989",
            "http://1.2.3.4",
            "https://my-pc.ddns.net:47989",
            "1.2.3.4/path",
            "1.2.3.4?foo=bar",
            "1.2.3.4#frag",
            "user@1.2.3.4",
            "[2001:db8::1",
            "2001:db8::1]",
            "[2001:db8::1]48000",
            "[2001:db8::1]:",
            "[2001:db8::1]:0",
            "[2001:db8::1]:65536",
            "[]:47989",
            "[notipv6]:47989",
            "foo bar",
            // All 16 malformed inputs from adversarial verification plus NUL/IPv4/IPv6 edge cases
            "host:47989:47989",
            "1.2.3.4:47989:80",
            "[fe80::1%eth0]:47989",
            "[:]",
            "[not:ipv6]:47989",
            "foo:bar:baz",
            ":::",
            "1.2\u0000.3.4",
            "1.2.3.4\u0000",
            "\u00001.2.3.4",
            "my\u0007host.com",
            "\u00A01.2.3.4",
            "my\u00A0host.com",
            "...",
            "host..com",
            ".example.com",
            "example.com.",
            "-example.com",
            "example-.com",
            "host\\path",
            "\uD83D\uDE00.com",
            veryLongHost.toString(),
            "999.999.999.999",
            "01.2.3.4",
            "1.2.3",
            "1:2:3:4:5:6:7",
            "1:2:3:4:5:6:7::8",
            "1::2::3",
            "12345::1"
        };

        for (String input : invalidInputs) {
            try {
                RemoteAddressHelper.parse(input);
                fail("Expected IllegalArgumentException for input: " + input);
            } catch (IllegalArgumentException expected) {
                // expected
            }
        }
    }

    @Test
    public void formatAndRoundTrip() {
        assertEquals("", RemoteAddressHelper.format(null));

        ComputerDetails.AddressTuple ipv4 = new ComputerDetails.AddressTuple("203.0.113.10", 47989);
        assertEquals("203.0.113.10:47989", RemoteAddressHelper.format(ipv4));
        assertEquals(ipv4, RemoteAddressHelper.parse(RemoteAddressHelper.format(ipv4)));

        ComputerDetails.AddressTuple host = new ComputerDetails.AddressTuple("my-pc.ddns.net", 48000);
        assertEquals("my-pc.ddns.net:48000", RemoteAddressHelper.format(host));
        assertEquals(host, RemoteAddressHelper.parse(RemoteAddressHelper.format(host)));

        ComputerDetails.AddressTuple ipv6 = new ComputerDetails.AddressTuple("2001:db8::1", 48000);
        assertEquals("[2001:db8::1]:48000", RemoteAddressHelper.format(ipv6));
        assertEquals(ipv6, RemoteAddressHelper.parse(RemoteAddressHelper.format(ipv6)));
    }
}
