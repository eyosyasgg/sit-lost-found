package core.app;

import core.accounts.AccountRepository;
import core.accounts.AccountService;
import core.model.*;
import core.reportui.ReportPhotos;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.*;

/** Session-only data for a presentation without a database or any campus credentials. */
final class OfflineDemo extends AccountRepository implements AppPorts.Reports {
    static final String EMAIL = "hana@example.invalid";
    static final String PASSWORD = "campus-demo-1";
    private final List<Student> students = new ArrayList<>();
    private final List<Item> reports = new ArrayList<>();

    OfflineDemo() throws SQLException {
        Student owner = new AccountService(this).registerStudent("Hana (Demo)", EMAIL, PASSWORD.toCharArray(),
                "000-000-0000", "@demo-0", "DEMO-1", "", 0);
        var now = LocalDateTime.now();
        int i = 0;
        for (String line : SAMPLE.strip().split("\\R")) {
            String[] f = line.split("[|]", -1);
            String id = "sit-demo-v1-" + i;
            boolean closed = i >= 14;
            var time = now.minusHours(7L * i);
            String contact = owner.getFormattedContactInfo();
            reports.add(i % 2 == 0
                    ? new LostItem(id, owner.getId(), owner.getFullName(), contact, f[1], f[3], f[0],
                            f[2], null, closed, time, f[4], f[5].equals("urgent"))
                    : new FoundItem(id, owner.getId(), owner.getFullName(), contact, f[1], f[3], f[0],
                            f[2], null, closed, time, f[4], f[5]));
            i++;
        }
    }

    @Override public Optional<User> findByEmail(String email) {
        return students.stream().filter(s -> s.getEmail().equalsIgnoreCase(email)).map(User.class::cast).findFirst();
    }

    @Override public void insertStudent(Student student) throws SQLException {
        if (findByEmail(student.getEmail()).isPresent() ||
                students.stream().anyMatch(s -> s.getStudentId().equals(student.getStudentId()))) {
            throw new SQLException("Duplicate demo student", "23505");
        }
        students.add(student);
    }

    @Override public List<Item> findAll() { return List.copyOf(reports); }

    @Override public void insert(Item item, Path file) throws SQLException {
        if (file != null) {
            try {
                ReportPhotos.attachLocal(item, file);
            } catch (IOException e) {
                throw new ReportAdapter.PhotoFailure(e);
            }
        }
        reports.add(0, item);
    }

    @Override public Item resolve(String id, User actor) {
        Item report = reports.stream().filter(r -> r.getId().equals(id)).findFirst().orElseThrow();
        report.markAsResolved(actor);
        return report;
    }

    // Same order as the bundled picture sheet. Each row holds category, title,
    // location, description, last seen or custody, and urgency or question.
    private static final String SAMPLE = """
            Electronics|Black wireless earbuds|Library, second floor|Left a matte charging case beside the window seats.|Monday after lunch|urgent
            Books & notes|Calculus notebook|Lecture hall B|Spiral notebook with a blue cover and graph paper.|With finder|What is written on the first page?
            Keys|Dorm room keys|Cafeteria entrance|Two small keys on a woven red loop.|After breakfast|urgent
            Bags|Olive canvas tote|Student center|A cloth bag with a stitched pocket and a book inside.|Student affairs desk|Which book is inside?
            ID & cards|Student ID in a clear sleeve|Main gate|Clear badge holder with a green lanyard.|Tuesday morning|urgent
            Other|Steel water bottle|Basketball court|Silver flask with mountains printed on the side.|Sports office|What color is the cap?
            Clothing|Navy hooded sweatshirt|Computer lab 2|Zip hoodie with a small embroidered star on the cuff.|Friday afternoon|
            Electronics|USB-C laptop charger|Engineering lab|White adapter with a braided charging cable.|Lab assistant|What wattage is printed on it?
            Books & notes|Physics lab manual|Science building|A softcover manual with handwritten notes and yellow tabs.|During the afternoon lab|
            Keys|Key ring with wooden charm|Library stairs|Three keys attached to a small carved charm.|Security desk|What shape is the charm?
            Bags|Grey laptop backpack|Campus shuttle stop|Grey backpack with a red zipper pull, containing class notes.|Last shuttle on Monday|urgent
            ID & cards|Bus pass in a card holder|Cafeteria|A transit pass inside a folding fabric sleeve.|Main gate security|What pattern is on the sleeve?
            Other|Foldable umbrella|Auditorium|Dark purple umbrella with a curved handle.|After the seminar|
            Clothing|Striped scarf|Reading room|Long knitted scarf draped over a chair near the entrance.|With finder|Which two colors are in the stripes?
            Electronics|Scientific calculator|Math classroom|Black calculator with a cracked slide case.|After the quiz|
            Books & notes|Red sketchbook|Design studio|A5 sketchbook with pencil drawings.|Studio desk|What is the first drawing?
            Clothing|Denim jacket|Student lounge|Light wash jacket with a fabric badge.|Wednesday afternoon|
            Keys|Bicycle lock key|Bike racks|Small key on a yellow plastic tag.|Security desk|What number is on the tag?
            ID & cards|Library card|Printing room|Library card in a blue holder.|Before lunch|
            Bags|Sports duffel|Gym entrance|Small black gym bag with a side pocket.|Sports office|Which team logo is on it?
            Other|Reading glasses|Seminar room 3|Round glasses in a brown case.|After the morning class|
            """;
}
