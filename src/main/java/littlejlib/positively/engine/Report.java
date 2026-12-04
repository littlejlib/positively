package littlejlib.positively.engine;

import java.util.ArrayList;
import java.util.List;

import datapotter.datahelper.Data;

/** What a scan found in one file. */
@Data
public final class Report extends Report_A {
    List<Framing> framing = new ArrayList<>();
    List<Finding> blockers = new ArrayList<>();
    List<Finding> cautions = new ArrayList<>();

    public int total() {
        return framing.size() + blockers.size() + cautions.size();
    }

    public boolean any() {
        return total() > 0;
    }
}
