package cn.edu.qhucraft.common;

import org.springframework.http.HttpStatus;

public class NotImplementedFeature extends DomainException {
    public NotImplementedFeature(String owner, String feature) {
        super(HttpStatus.NOT_IMPLEMENTED, "NOT_IMPLEMENTED",
                "Feature not implemented yet. Owner: " + owner + ", feature: " + feature);
    }
}
