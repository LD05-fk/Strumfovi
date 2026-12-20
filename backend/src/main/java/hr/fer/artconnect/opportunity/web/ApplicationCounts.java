package hr.fer.artconnect.opportunity.web;

public record ApplicationCounts(
        long total,
        long submitted,
        long underReview,
        long needsInfo,
        long accepted,
        long rejected
) {
    public static final ApplicationCounts ZERO = of(0, 0, 0, 0, 0);

    /** {@code total} je zbroj ostalih pet; povučene prijave se ne broje. */
    public static ApplicationCounts of(long submitted, long underReview, long needsInfo, long accepted,
            long rejected) {
        return new ApplicationCounts(submitted + underReview + needsInfo + accepted + rejected,
                submitted, underReview, needsInfo, accepted, rejected);
    }
}
