package core.model;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.UUID;

public abstract class Item {
    private final String id;
    private final String reporterId;
    private final String reporterName;
    private final String reporterContactInfo;
    private String title;
    private String description;
    private String categoryTag;
    private String location;
    private String imageUrl;
    private boolean resolved;
    private final LocalDateTime createdAt;

    // New item reported by a user
    protected Item(User reporter, String title, String description,
                   String categoryTag, String location, String imageUrl) {
        if (reporter == null) {
            throw new IllegalArgumentException("Reporter is required");
        }
        this.id = UUID.randomUUID().toString();
        this.reporterId = reporter.getId();
        this.reporterName = reporter.getFullName();
        this.reporterContactInfo = reporter.getFormattedContactInfo();
        setTitle(title);
        setDescription(description);
        setCategoryTag(categoryTag);
        setLocation(location);
        this.imageUrl = imageUrl;
        this.resolved = false;
        this.createdAt = LocalDateTime.now();
    }

    // Item loaded from the database
    protected Item(String id, String reporterId, String reporterName,
                   String reporterContactInfo, String title, String description,
                   String categoryTag, String location, String imageUrl,
                   boolean resolved, LocalDateTime createdAt) {
        this.id = requireText(id, "id");
        this.reporterId = requireText(reporterId, "reporterId");
        this.reporterName = reporterName;
        this.reporterContactInfo = reporterContactInfo;
        setTitle(title);
        setDescription(description);
        setCategoryTag(categoryTag);
        setLocation(location);
        this.imageUrl = imageUrl;
        this.resolved = resolved;
        this.createdAt = (createdAt != null) ? createdAt : LocalDateTime.now();
    }

    public abstract String getReportType();
    public abstract String getStatusSummary();

    // Only the original reporter or staff with retrieval approval may resolve.
    // The answer does not depend on whether the item is already resolved.
    public boolean canResolve(User actor) {
        if (actor == null) {
            return false;
        }
        boolean isReporter = actor.getId() != null && actor.getId().equals(reporterId);
        boolean isApprover = actor instanceof Staff staff && staff.canApproveRetrieval();
        return isReporter || isApprover;
    }

    // Resolving twice is allowed for an authorized actor and changes nothing.
    public void markAsResolved(User actor) {
        if (actor == null) {
            throw new SecurityException("No user given");
        }
        if (!canResolve(actor)) {
            throw new SecurityException("Only the reporter or approved staff can resolve this item");
        }
        this.resolved = true;
    }

    public boolean matchesQuery(String keyword, String selectedTag) {
        String tag = normalize(selectedTag);
        boolean tagOk = tag.isEmpty() || tag.equals("all") || tag.equals(normalize(categoryTag));
        if (!tagOk) return false;
        String k = normalize(keyword);
        if (k.isEmpty()) return true;
        return contains(title, k) || contains(description, k) || contains(location, k);
    }

    // Locale.ROOT keeps matching the same on every computer's language setting.
    private static String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean contains(String field, String k) {
        return field != null && field.toLowerCase(Locale.ROOT).contains(k);
    }

    private static String requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value.trim();
    }

    public String getId() {
         return id; 
    }
    public String getReporterId() {
         return reporterId; 
        }
    public String getReporterName() {
         return reporterName; 
        }
    public String getReporterContactInfo() {
         return reporterContactInfo; 
        }
    public String getTitle() {
         return title; 
        }
    public String getDescription() {
         return description; 
        }
    public String getCategoryTag() {
         return categoryTag; 
        }
    public String getLocation() {
         return location; 
        }
    public String getImageUrl() {
         return imageUrl; 
        }
    public boolean isResolved() {
         return resolved; 
        }
    public LocalDateTime getCreatedAt() {
         return createdAt; 
        }

    public void setTitle(String title) {
         this.title = requireText(title, "title"); 
        }
    public void setDescription(String description) {
         this.description = requireText(description, "description"); 
        }
    public void setCategoryTag(String categoryTag) {
         this.categoryTag = requireText(categoryTag, "categoryTag"); 
        }
    public void setLocation(String location) {
         this.location = requireText(location, "location"); 
        }
    public void setImageUrl(String imageUrl) {
         this.imageUrl = imageUrl; 
        }

    @Override
    public String toString() {
        return "[" + getReportType() + "] " + title + " @ " + location
                + (resolved ? " (resolved)" : "");
    }
}
