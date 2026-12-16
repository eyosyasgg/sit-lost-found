package core.model;

public class Staff extends User {

    private String staffRole;
    private boolean canApproveRetrieval;


    // Standard constructor: permission is false by default.
    public Staff(String fullName, String email,
                 String passwordHashString, String phoneNumber,
                 String telegramTag, String staffRole) {

        this(fullName, email, passwordHashString,
             phoneNumber, telegramTag, staffRole, false);
    }


    // Full constructor: allows an explicit permission value.
    public Staff(String fullName, String email,
                 String passwordHashString, String phoneNumber,
                 String telegramTag, String staffRole,
                 boolean canApproveRetrieval) {

        super(fullName, email, passwordHashString,
              phoneNumber, telegramTag);

        setStaffRole(staffRole);
        this.canApproveRetrieval = canApproveRetrieval;
    }


    // Reconstruction constructor: preserves the database ID.
    public Staff(String id, String fullName, String email,
                 String passwordHashString, String phoneNumber,
                 String telegramTag, String staffRole,
                 boolean canApproveRetrieval) {

        super(id, fullName, email, passwordHashString,
              phoneNumber, telegramTag);

        setStaffRole(staffRole);
        this.canApproveRetrieval = canApproveRetrieval;
    }


    // Returns the staff role.
    public String getStaffRole() {
        return staffRole;
    }


    // Updates the staff role after validation.
    public void setStaffRole(String staffRole) {

        if (staffRole == null || staffRole.isBlank()) {
            throw new IllegalArgumentException(
                "Staff role cannot be null or blank."
            );
        }

        this.staffRole = staffRole.trim();
    }


    // Returns the retrieval approval permission.
    public boolean canApproveRetrieval() {
        return canApproveRetrieval;
    }


    // Updates the retrieval approval permission.
    public void setCanApproveRetrieval(boolean canApproveRetrieval) {
        this.canApproveRetrieval = canApproveRetrieval;
    }


    // Returns the staff display badge.
    @Override
    public String getDisplayBadge() {

        if (staffRole.equalsIgnoreCase("Campus Security Officer")
                && canApproveRetrieval) {

            return "Verified Security Staff";
        }

        return "General Staff";
    }


    // Returns the staff information as a String.
    @Override
    public String toString() {

        return super.toString()
                + " | Staff Role: " + staffRole
                + " | Can Approve Retrieval: " + canApproveRetrieval;
    }
}