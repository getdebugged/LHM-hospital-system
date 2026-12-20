package lhm.ocl;

/** The three kinds of OCL constraint used in Task 2. */
public enum OclKind {
    /** {@code inv}: must be true for every object of the context class at all stable times. */
    INVARIANT("inv"),
    /** {@code pre}: must be true when an operation is called (the caller's duty). */
    PRECONDITION("pre"),
    /** {@code post}: must be true when the operation returns (the operation's promise). */
    POSTCONDITION("post");

    private final String keyword;

    OclKind(String keyword) {
        this.keyword = keyword;
    }

    /** @return the OCL keyword: inv, pre or post */
    public String keyword() {
        return keyword;
    }
}
