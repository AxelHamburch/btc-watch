package app.btcwatch;

public class LogicTest {
    private static int failed;

    private static void check(String name, Object expected, Object actual) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            failed++;
            System.out.println("FAIL " + name + ": expected " + expected + ", got " + actual);
        }
    }

    private static String bold(long sats) {
        String s = Logic.btc(sats);
        return s.substring(Logic.significantStart(s));
    }

    public static void main(String[] args) {
        String[] valid = {
            "1A1zP1eP5QGefi2DMPTfTL5SLmv7DivfNa",
            "3J98t1WpEZ73CNmQviecrnyiWrnqRhWNLy",
            "bc1qw508d6qejxtdg4y5r3zarvary0c5xw7kv8f3t4",
            "bc1p0xlxvlhemja6c4dqv22uapctqupfhlxm9h8z3k2e72q4k9hcz7vqzk5jj0",
        };
        for (String a : valid) check("valid " + a, a, Logic.normalize(a));
        check("uri", valid[2], Logic.normalize("bitcoin:" + valid[2].toUpperCase() + "?amount=1"));
        String[] invalid = {
            "", "1A1zP1eP5QGefi2DMPTfTL5SLmv7DivfNb", "bc1qw508d6qejxtdg4y5r3zarvary0c5xw7kv8f3t5",
            "bc1qW508d6qejxtdg4y5r3zarvary0c5xw7kv8f3t4", "tb1qw508d6qejxtdg4y5r3zarvary0c5xw7kxpjzsx",
            "bc1p0xlxvlhemja6c4dqv22uapctqupfhlxm9h8z3k2e72q4k9hcz7vqh2y7hd",  // taproot with bech32
        };
        for (String a : invalid) check("invalid " + a, null, Logic.normalize(a));

        String[] labels = {"Zoo", "über", "Bank", "apfel", "Uhr"};
        java.util.Arrays.sort(labels, Logic::compareLabels);
        check("sort", "apfel Bank über Uhr Zoo", String.join(" ", labels));
        check("label", "Tresor", Logic.labelOrDefault(" Tresor ", valid[0]));
        check("no label", "1A1zP1eP5Q…", Logic.labelOrDefault(" ", valid[0]));
        check("bold small", "10000 BTC", bold(10_000L));
        check("bold whole", "1,00005000 BTC", bold(100_005_000L));
        check("bold one satoshi", "1 BTC", bold(1L));
        check("bold zero", "0 BTC", bold(0L));
        check("btc", "1,00005000 BTC", Logic.btc(100_005_000L));
        check("blockstream", Logic.BLOCKSTREAM, Logic.normalizeServer(Logic.BLOCKSTREAM));
        check("explorer", "https://blockstream.info/address/abc", Logic.explorerUrl(Logic.BLOCKSTREAM, "abc"));
        check("explorer lan", "http://192.168.1.10:3006/address/abc",
                Logic.explorerUrl("http://192.168.1.10:3006/api", "abc"));
        check("https", "https://mempool.space/api", Logic.normalizeServer("https://mempool.space/api/"));
        check("lan", "http://192.168.1.10:3006/api", Logic.normalizeServer("http://192.168.1.10:3006/api"));
        check("public http", null, Logic.normalizeServer("http://example.com/api"));
        check("spoof", null, Logic.normalizeServer("http://10.0.0.1.example.com/api"));

        System.out.println(failed == 0 ? "OK" : failed + " failed");
        System.exit(failed == 0 ? 0 : 1);
    }
}
