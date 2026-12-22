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
        System.out.println("Offline demo, resources and JDBC driver passed");
    }
}
