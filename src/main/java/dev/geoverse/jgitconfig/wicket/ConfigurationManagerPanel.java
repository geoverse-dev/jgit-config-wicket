package dev.geoverse.jgitconfig.wicket;
import org.apache.wicket.markup.html.panel.Panel;

import org.apache.wicket.markup.html.link.Link;
import org.apache.wicket.markup.html.WebMarkupContainer;
public final class ConfigurationManagerPanel extends Panel {
 public ConfigurationManagerPanel(String id,ConfigHost host){super(id);
 add(new StatusPanel("p0",host));
 add(new ChangesPanel("p1",host));
 add(new HistoryPanel("p2",host));
 add(new FilesPanel("p3",host));
 add(new BranchesPanel("p4",host));
 add(new VersionsPanel("p5",host));
 add(new RestorePanel("p6",host));
 add(new IgnoreRulesPanel("p7",host));
 add(new RemotesPanel("p8",host));
 }
}
