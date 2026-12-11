package FJSP_MODEL;

import java.util.List;

public class Job {
    public int job_id;
    public List<Operation> operations;

    public Job(int job_id, List<Operation> operations){
        this.job_id=job_id;
        this.operations=operations;
    }
}
