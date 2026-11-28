package p;

/*
 * Decompiled with CFR 0.152.
 */

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import com.livecvd.settings.SettingsModel;
import p.A;

public final class Aa {
    public static final int INITIAL_THRESHOLD = 4;
    public static final int POST_CONTRADICTION_THRESHOLD = 8;
    public static final int EVIDENCE_SLOTS = 8;
    public static final long UNKNOWN_LEVEL = Long.MIN_VALUE;
    private long contractGeneration = 1L;
    private int requiredSupport = 4;
    private Ac priceState = Ac.UNRESOLVED;
    private Ae priceCandidate;
    private final LinkedHashSet<Af> priceEvidence = new LinkedHashSet(8);
    private Ac aggressorState = Ac.UNRESOLVED;
    private A aggressorCandidate;
    private final LinkedHashSet<AggressorEvidence> aggressorEvidence =
            new LinkedHashSet<>(8);
    private String lastTransition = "INITIAL";
    private long neutralPriceCount;
    private long duplicatePriceCount;
    private long neutralAggressorCount;
    private long duplicateAggressorCount;
    private long staleGenerationCount;
    private long contradictionCount;

    public Ag observePrice(double d, Double d2, p.A.QuoteSnapshot a, long l, long l2, SettingsModel settingsModel) {
        Af af;
        boolean bl;
        Ad ad;
        Ae ae;
        Ad ad2;
        if (l2 != this.contractGeneration) {
            this.staleGenerationCount = p.Aa.saturatingIncrement(this.staleGenerationCount);
            return Ag.neutral(this.contractGeneration);
        }
        if (!p.Aa.usableQuote(a, l, settingsModel)) {
            this.neutralPriceCount = p.Aa.saturatingIncrement(this.neutralPriceCount);
            return Ag.neutral(this.contractGeneration);
        }
        Ad ad3 = p.Aa.normalizeRaw(d);
        Ad ad4 = ad2 = d2 == null ? Ad.invalid() : p.Aa.normalizeDivided(d, d2);
        if (ad3.valid && ad2.valid && ad3.level == ad2.level) {
            if (!p.Aa.matchesExactlyOneSide(ad3.level, a)) {
                this.neutralPriceCount = p.Aa.saturatingIncrement(this.neutralPriceCount);
                return Ag.neutral(this.contractGeneration);
            }
            ae = Ae.EQUIVALENT;
            ad = p.Aa.equivalent(ad3, ad2);
        } else {
            boolean bl2;
            bl = ad3.valid && p.Aa.matchesExactlyOneSide(ad3.level, a);
            boolean bl3 = bl2 = ad2.valid && p.Aa.matchesExactlyOneSide(ad2.level, a);
            if (bl == bl2) {
                this.neutralPriceCount = p.Aa.saturatingIncrement(this.neutralPriceCount);
                return Ag.neutral(this.contractGeneration);
            }
            ae = bl ? Ae.RAW_PRICE_LEVEL : Ae.REAL_PRICE_DIVIDED_BY_PIPS;
            Ad ad5 = ad = bl ? ad3 : ad2;
        }
        if (this.priceState == Ac.VERIFIED) {
            if (this.priceCandidate != ae) {
                long l3 = this.contractGeneration;
                this.rotateAfterContradiction("PRICE_CONTRADICTION:" + String.valueOf((Object)this.priceCandidate) + "->" + String.valueOf((Object)ae));
                return new Ag(true, false, true, ae, ad.level, ad.identity, l3);
            }
            return new Ag(true, false, false, ae, ad.level, ad.identity, this.contractGeneration);
        }
        boolean bl4 = bl = this.priceCandidate != null && this.priceCandidate != ae;
        if (bl && this.priceState != Ac.VERIFIED) {
            this.priceEvidence.clear();
            this.priceCandidate = null;
            this.priceState = Ac.UNRESOLVED;
            this.clearAggressorForPriceChange();
            this.lastTransition = "PRICE_PROVISIONAL_SWITCH:" + String.valueOf((Object)ae);
        }
        if (this.priceCandidate == null) {
            this.priceCandidate = ae;
        }
        if (!this.priceEvidence.add(af = new Af(this.contractGeneration, ae, l, ad.identity, ad.level, a.generation, a.bestBidTicks, a.bestAskTicks))) {
            this.duplicatePriceCount = p.Aa.saturatingIncrement(this.duplicatePriceCount);
            return new Ag(true, false, false, ae, ad.level, ad.identity, this.contractGeneration);
        }
        if (this.priceEvidence.size() > 8) {
            throw new IllegalStateException("PRICE evidence slots exceeded");
        }
        boolean bl5 = false;
        if (this.priceState != Ac.VERIFIED) {
            this.priceState = Ac.PROVISIONAL;
            if (this.priceEvidence.size() == this.requiredSupport) {
                this.priceState = Ac.VERIFIED;
                bl5 = true;
                this.lastTransition = "PRICE_VERIFIED:" + String.valueOf((Object)ae);
                this.clearAggressorForPriceChange();
            }
        }
        return new Ag(true, bl5, false, ae, ad.level, ad.identity, this.contractGeneration);
    }

    public Ab observeAggressor(Boolean bl, long l, p.A.QuoteSnapshot a, long l2, long l3, SettingsModel settingsModel, boolean bl2) {
        AggressorEvidence  aa;
        A a2;
        boolean bl3;
        if (l3 != this.contractGeneration) {
            this.staleGenerationCount = p.Aa.saturatingIncrement(this.staleGenerationCount);
            return Ab.neutral(this.contractGeneration);
        }
        if (!bl2 || this.priceState != Ac.VERIFIED || bl == null || !p.Aa.usableQuote(a, l2, settingsModel)) {
            this.neutralAggressorCount = p.Aa.saturatingIncrement(this.neutralAggressorCount);
            return Ab.neutral(this.contractGeneration);
        }
        boolean bl4 = l == a.bestBidTicks;
        boolean bl5 = bl3 = l == a.bestAskTicks;
        if (bl4 == bl3) {
            this.neutralAggressorCount = p.Aa.saturatingIncrement(this.neutralAggressorCount);
            return Ab.neutral(this.contractGeneration);
        }
        boolean bl6 = bl3;
        A a3 = a2 = bl == bl6 ? A.TRUE_MEANS_BUY : A.TRUE_MEANS_SELL;
        if (this.aggressorState == Ac.VERIFIED) {
            if (this.aggressorCandidate != a2) {
                long l4 = this.contractGeneration;
                this.rotateAfterContradiction("AGGRESSOR_CONTRADICTION:" + String.valueOf((Object)this.aggressorCandidate) + "->" + String.valueOf((Object)a2));
                return new Ab(true, false, true, a2, null, l4);
            }
            return new Ab(true, false, false, a2, this.interpret(bl), this.contractGeneration);
        }
        if (this.aggressorCandidate != null && this.aggressorCandidate != a2 && this.aggressorState != Ac.VERIFIED) {
            this.aggressorEvidence.clear();
            this.aggressorCandidate = null;
            this.aggressorState = Ac.UNRESOLVED;
            this.lastTransition = "AGGRESSOR_PROVISIONAL_SWITCH:" + String.valueOf((Object)a2);
        }
        if (this.aggressorCandidate == null) {
            this.aggressorCandidate = a2;
        }
        if (!this.aggressorEvidence.add(aa = new AggressorEvidence(this.contractGeneration, this.priceCandidate, l2, l, bl, a.generation, a.bestBidTicks, a.bestAskTicks))) {
            this.duplicateAggressorCount = p.Aa.saturatingIncrement(this.duplicateAggressorCount);
            return new Ab(true, false, false, a2, this.interpret(bl), this.contractGeneration);
        }
        if (this.aggressorEvidence.size() > 8) {
            throw new IllegalStateException("AGGRESSOR evidence slots exceeded");
        }
        boolean bl7 = false;
        if (this.aggressorState != Ac.VERIFIED) {
            this.aggressorState = Ac.PROVISIONAL;
            if (this.aggressorEvidence.size() == this.requiredSupport) {
                this.aggressorState = Ac.VERIFIED;
                bl7 = true;
                this.lastTransition = "AGGRESSOR_VERIFIED:" + String.valueOf((Object)a2);
            }
        }
        return new Ab(true, bl7, false, a2, this.interpret(bl), this.contractGeneration);
    }

    public boolean contractVerified() {
        return this.priceState == Ac.VERIFIED && this.aggressorState == Ac.VERIFIED;
    }

    public boolean matchingEvidenceUsable(long l, p.Ab ab) {
        return this.contractVerified() && ab != null && ab.isMatchingEvidenceRetentionAllowed() && ab.acceptsValidationSerial(l);
    }

    public boolean publicOutputUsable(p.Ab ab) {
        return this.contractVerified() && ab != null && ab.isOutputUsable();
    }

    public Boolean interpret(boolean bl) {
        if (this.aggressorState != Ac.VERIFIED || this.aggressorCandidate == null) {
            return null;
        }
        return this.aggressorCandidate == A.TRUE_MEANS_BUY ? bl : !bl;
    }

    public void clearInitial() {
        if (this.contractGeneration == Long.MAX_VALUE) {
            throw new IllegalStateException("CONTRACT_GENERATION_EXHAUSTED");
        }
        ++this.contractGeneration;
        this.requiredSupport = 4;
        this.resetDimensions();
        this.lastTransition = "ADMINISTRATIVE_CLEAR";
    }

    public void resetForAttachment() {
        this.contractGeneration = 1L;
        this.requiredSupport = 4;
        this.resetDimensions();
        this.lastTransition = "ATTACHMENT_RESET";
    }

    private void rotateAfterContradiction(String string) {
        if (this.contractGeneration == Long.MAX_VALUE) {
            throw new IllegalStateException("CONTRACT_GENERATION_EXHAUSTED");
        }
        this.priceState = Ac.CONTRADICTED;
        this.lastTransition = string;
        this.contradictionCount = p.Aa.saturatingIncrement(this.contradictionCount);
        ++this.contractGeneration;
        this.requiredSupport = 8;
        this.resetDimensions();
    }

    private void resetDimensions() {
        this.priceState = Ac.UNRESOLVED;
        this.priceCandidate = null;
        this.priceEvidence.clear();
        this.aggressorState = Ac.UNRESOLVED;
        this.aggressorCandidate = null;
        this.aggressorEvidence.clear();
    }

    private void clearAggressorForPriceChange() {
        this.aggressorState = Ac.UNRESOLVED;
        this.aggressorCandidate = null;
        this.aggressorEvidence.clear();
    }

    private static boolean usableQuote(p.A.QuoteSnapshot a, long l, SettingsModel settingsModel) {
        return a != null && settingsModel != null && l > 0L && a.hasCompleteUsableQuote(l, settingsModel);
    }

    private static boolean matchesExactlyOneSide(long l, p.A.QuoteSnapshot a) {
        boolean bl = l == a.bestBidTicks;
        boolean bl2 = l == a.bestAskTicks;
        return bl ^ bl2;
    }

    public static Ad normalizeRaw(double d) {
        if (!Double.isFinite(d) || d > 9.223372036854776E18 || d < -9.223372036854776E18) {
            return Ad.invalid();
        }
        long l = Math.round(d);
        long l2 = Double.doubleToRawLongBits(d);
        String string = "RAW|" + p.Aa.component(p.Aa.hex16(l2)) + "|" + p.Aa.component(Long.toString(l));
        return new Ad(true, l, string, l2, 0L);
    }

    public static Ad normalizeDivided(double d, double d2) {
        if (!Double.isFinite(d) || !Double.isFinite(d2) || d2 <= 0.0) {
            return Ad.invalid();
        }
        double d3 = d / d2;
        if (!Double.isFinite(d3) || d3 > 9.223372036854776E18 || d3 < -9.223372036854776E18) {
            return Ad.invalid();
        }
        long l = Math.round(d3);
        long l2 = Double.doubleToRawLongBits(d);
        long l3 = Double.doubleToRawLongBits(d2);
        String string = "DIV|" + p.Aa.component(p.Aa.hex16(l2)) + "|" + p.Aa.component(p.Aa.hex16(l3)) + "|" + p.Aa.component(Long.toString(l));
        return new Ad(true, l, string, l2, l3);
    }

    public static Ad equivalent(Ad ad, Ad ad2) {
        if (ad == null || ad2 == null || !ad.valid || !ad2.valid || ad.level != ad2.level) {
            return Ad.invalid();
        }
        String string = "EQ|" + p.Aa.component(ad.identity) + "|" + p.Aa.component(ad2.identity) + "|" + p.Aa.component(Long.toString(ad.level));
        return new Ad(true, ad.level, string, ad.rawBits, ad2.pipsBits);
    }

    private static String component(String string) {
        byte[] byArray = string.getBytes(StandardCharsets.UTF_8);
        return byArray.length + ":" + string;
    }

    private static String hex16(long l) {
        return String.format(Locale.ROOT, "%016X", l);
    }

    private static long saturatingIncrement(long l) {
        return l == Long.MAX_VALUE ? l : l + 1L;
    }

    public long contractGeneration() {
        return this.contractGeneration;
    }

    public int requiredSupport() {
        return this.requiredSupport;
    }

    public Ac priceState() {
        return this.priceState;
    }

    public Ac aggressorState() {
        return this.aggressorState;
    }

    public Ae priceCandidate() {
        return this.priceCandidate;
    }

    public A aggressorCandidate() {
        return this.aggressorCandidate;
    }

    public int priceSupport() {
        return this.priceEvidence.size();
    }

    public int aggressorSupport() {
        return this.aggressorEvidence.size();
    }

    public Set<Af> priceEvidenceSnapshot() {
        return Set.copyOf(this.priceEvidence);
    }

    public Set<AggressorEvidence> aggressorEvidenceSnapshot() {
        return Set.copyOf(this.aggressorEvidence);
    }

    public String lastTransition() {
        return this.lastTransition;
    }

    public long neutralPriceCount() {
        return this.neutralPriceCount;
    }

    public long duplicatePriceCount() {
        return this.duplicatePriceCount;
    }

    public long neutralAggressorCount() {
        return this.neutralAggressorCount;
    }

    public long duplicateAggressorCount() {
        return this.duplicateAggressorCount;
    }

    public long staleGenerationCount() {
        return this.staleGenerationCount;
    }

    public long contradictionCount() {
        return this.contradictionCount;
    }

    public static enum Ac {
        UNRESOLVED,
        PROVISIONAL,
        VERIFIED,
        CONTRADICTED;

    }

    public record Ag(boolean decisive, boolean promoted, boolean contradicted, Ae candidate, long normalizedLevel, String conversionIdentity, long generation) {
        public static Ag neutral(long l) {
            return new Ag(false, false, false, null, Long.MIN_VALUE, "", l);
        }
    }

    public record Ad(
            boolean valid,
            long level,
            String identity,
            long rawBits,
            long pipsBits
    ) {
        public Ad {
            identity = identity == null ? "" : identity;
        }

        public static Ad invalid() {
            return new Ad(
                    false,
                    Long.MIN_VALUE,
                    "",
                    0L,
                    0L
            );
        }
    }

    public static enum Ae {
        RAW_PRICE_LEVEL,
        REAL_PRICE_DIVIDED_BY_PIPS,
        EQUIVALENT;

    }

    public record Af(
            long contractGeneration,
            Ae candidate,
            long tradeTimestampNs,
            String conversionIdentity,
            long normalizedPriceLevel,
            long bboGeneration,
            long bestBidTicks,
            long bestAskTicks
    ) {
        public Af {
            Objects.requireNonNull(candidate, "candidate");
            Objects.requireNonNull(conversionIdentity, "conversionIdentity");
        }
    }

    public record Ab(
            boolean decisive,
            boolean promoted,
            boolean contradicted,
            A candidate,
            Boolean aggressorIsBuy,
            long generation
    ) {
        public static Ab neutral(long generation) {
            return new Ab(
                    false,
                    false,
                    false,
                    null,
                    null,
                    generation
            );
        }
    }

    public static enum A {
        TRUE_MEANS_BUY,
        TRUE_MEANS_SELL;

    }


    public record AggressorEvidence(
            long contractGeneration,
            Ae verifiedPriceCandidate,
            long tradeTimestampNs,
            long normalizedPriceLevel,
            boolean rawAggressorFlag,
            long bboGeneration,
            long bestBidTicks,
            long bestAskTicks
    ) {
        public AggressorEvidence {
            Objects.requireNonNull(
                    verifiedPriceCandidate,
                    "verifiedPriceCandidate"
            );
        }
    }

}


