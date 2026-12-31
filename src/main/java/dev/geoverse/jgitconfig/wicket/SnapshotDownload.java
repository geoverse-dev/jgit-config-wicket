package dev.geoverse.jgitconfig.wicket;

import org.apache.wicket.model.IModel;
import org.apache.wicket.request.resource.AbstractResource;
import org.apache.wicket.request.resource.ContentDisposition;

/** Reauthorizes and revalidates on the actual resource request, not only page render. */
public final class SnapshotDownload extends AbstractResource {
    private final ConfigHost host;
    private final IModel<String> revision;
    public SnapshotDownload(ConfigHost host, IModel<String> revision) { this.host = host; this.revision = revision; }
    @Override protected ResourceResponse newResourceResponse(Attributes attributes) {
        var response = new ResourceResponse();
        response.setCacheDuration(java.time.Duration.ZERO);
        try {
            host.authorize(ConfigHost.Access.READ);
            byte[] bytes;
            String immutable;
            try (var config = host.open()) {
                immutable = config.history(revision.getObject(), 1).get(0).id();
                bytes = config.export(immutable);
            }
            response.setContentType("application/zip");
            response.setContentDisposition(ContentDisposition.ATTACHMENT);
            response.setFileName("catalog-" + immutable + ".zip");
            response.setContentLength(bytes.length);
            response.setWriteCallback(new WriteCallback() {
                @Override public void writeData(Attributes request) { request.getResponse().write(bytes); }
            });
        } catch (Exception denied) { response.setError(403); }
        return response;
    }
}
