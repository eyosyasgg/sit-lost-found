package core.app;

import java.nio.file.Path;
import core.accounts.AccountView;
import core.app.AppPorts.*;
import core.model.Item;
import core.model.User;
import core.reports.FeedView;
import core.reportui.ReportDetails;
import core.reportui.ReportForm;
import javafx.scene.Parent;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

final class ViewAdapter implements Views {
    private final boolean demo;

    ViewAdapter(boolean demo) {
        this.demo = demo;
    }

    @Override
    public Form signIn(Consumer<SignInRequest> submit, Runnable register) {
        AccountView view = new AccountView();
        Parent node = view.signIn(request -> submit.accept(
                new SignInRequest(request.email(), request.password())), register,
                demo ? OfflineDemo.EMAIL : "", demo ? OfflineDemo.PASSWORD : "");
        return new BoundForm(node, view::setBusy, view::showMessage);
    }

    @Override
    public Form register(Consumer<RegisterRequest> submit, Runnable cancel) {
        AccountView view = new AccountView();
        Parent node = view.register(request -> submit.accept(new RegisterRequest(
                request.fullName(), request.email(), request.password(), request.phoneNumber(),
                request.telegramTag(), request.studentId(), request.dormBlock(), request.dormNumber())), cancel);
        return new BoundForm(node, view::setBusy, view::showMessage);
    }

    @Override
    public Parent profile(User user) {
        return new AccountView().profile(user);
    }

    @Override
    public Feed feed(Consumer<Item> open) {
        return new BoundFeed(new FeedView(open));
    }

    @Override
    public Form reportForm(User user, BiConsumer<Item, Path> save, Runnable cancel) {
        ReportForm view = new ReportForm();
        return new BoundForm(view.create(user, save, cancel), view::setBusy, view::showMessage);
    }

    @Override
    public Parent reportDetails(Item item, User user, Runnable resolve, Consumer<String> openPhoto) {
        return new ReportDetails().show(item, user, resolve, openPhoto);
    }

    private record BoundForm(Parent node, Consumer<Boolean> busy, Consumer<String> message)
            implements Form {
        @Override public void setBusy(boolean value) { busy.accept(value); }
        @Override public void showMessage(String text) { message.accept(text); }
    }

    private record BoundFeed(FeedView view) implements Feed {
        @Override public Parent node() { return view.node(); }
        @Override public void setItems(List<Item> items) { view.setItems(items); }
    }
}
