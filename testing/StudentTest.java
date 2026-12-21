package testing;

import core.model.Student;

public class StudentTest {
    public static void main(String[] args) {
        Student student = new Student("Sam", " SAM@example.org ", "fixture", "123", "@sam", "S1");
        assert student.getEmail().equals("sam@example.org");
        assert student.getDormBlock().equals("Off-Campus");
        assert student.getDormNumber() == 0;

        Student restored = new Student(student.getId(), "Sam", "sam@example.org", "fixture",
                "123", "@sam", "S1", "Block A", 12);
        assert restored.getId().equals(student.getId());
        assert restored.getDormNumber() == 12;
        System.out.println("student tests passed");
    }
}
