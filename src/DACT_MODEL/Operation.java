package DACT_MODEL;

import java.util.List;

public class Operation {
    public int operation_id;
    public int job_id;
    public int process_id;

    public Operation(int operation_id, int process_id, int job_id){
        this.operation_id=operation_id;
        this.process_id=process_id;
        this.job_id=job_id;
    }
}
