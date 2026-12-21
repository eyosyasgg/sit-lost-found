package testing;

import core.model.FoundItem;
import core.model.LostItem;
import core.model.Staff;
import core.model.Student;

public class ReportTest {
    public static void main(String[] args) {
        Student owner = new Student("Sam", "sam@example.org", "fixture", "123", "@sam", "S1");
        Staff staff = new Staff("Ali", "ali@example.org", "fixture", "456", "@ali", "Security");
        LostItem lost = new LostItem(owner, "Keys", "Silver ring", "Keys", "Library", null);
        FoundItem found = new FoundItem(owner, "Hat", "Blue", "Clothing", "Gate", null);

        assert lost.matchesQuery("library", "Keys");
        assert !lost.matchesQuery("silver", "Clothing");
        assert found.getDropoffLocation().equals("With finder");
        try {
            lost.markAsResolved(staff);
            throw new AssertionError("unapproved staff resolved a report");
        } catch (SecurityException expected) {
            assert !lost.isResolved();
        }
        lost.markAsResolved(owner);
        assert lost.isResolved();
        System.out.println("report tests passed");
    }
}
