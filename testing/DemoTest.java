package core.app;

import core.accounts.AccountService;
import core.model.Item;

public class DemoTest {
    public static void main(String[] args) throws Exception {
        OfflineDemo demo = new OfflineDemo();
        var service = new AccountService(demo);
        var owner = service.signIn(OfflineDemo.EMAIL, OfflineDemo.PASSWORD.toCharArray()).orElseThrow();
        assert demo.findAll().size() == 21;
        assert demo.findAll().stream().filter(Item::isResolved).count() == 7;
        assert demo.findAll().stream().map(Item::getCategoryTag).distinct().count() == 7;
        var first = demo.findAll().get(0);
        demo.resolve(first.getId(), owner);
        assert first.isResolved();
        assert !new OfflineDemo().findAll().get(0).isResolved();
        assert Class.forName("org.postgresql.Driver") != null;
        assert Launcher.class.getResource("app.css") != null;
        assert Launcher.class.getResource("/core/reportui/demo-items.png") != null;
        var found = CampusApi.decodeReport(com.google.gson.JsonParser.parseString("""
                {"id":"r","report_type":"FOUND","reporter_id":"u","reporter_name":"Demo",
                 "reporter_contact_info":"@demo","title":"Bag","description":"Red","category_tag":"Other",
                 "location":"Gym","dropoff_location":"Office","urgent":null,"created_at":"2026-10-01T12:34:56"}
                """));
        assert found instanceof core.model.FoundItem;
        var staff = CampusApi.decodeAccount(com.google.gson.JsonParser.parseString("""
                {"id":"s","user_type":"STAFF","full_name":"Demo","email":"staff@example.invalid",
                 "phone":"000","telegram":"@demo","dorm_number":null,"staff_role":"Desk","can_approve_retrieval":true}
                """));
        assert staff instanceof core.model.Staff && found.canResolve(staff);
        System.out.println("Offline demo, resources, JDBC driver and campus response mapping passed");
    }
}
