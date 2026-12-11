package DACT_MODEL;

import java.util.ArrayList;
import java.util.List;

public class Job {
    public int job_id;
    public String seq;
    public ArrayList<List<Operation>> operations;
    public int if_processed;
    public Job(int job_id, String seq, ArrayList<List<Operation>> operations, int if_processed){
        this.job_id=job_id;
        this.seq=seq;
        this.operations=operations;
        this.if_processed=if_processed;
    }
}
