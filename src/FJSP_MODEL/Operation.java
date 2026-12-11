package FJSP_MODEL;

import java.util.List;

public class Operation {
    public int operation_id;
    public List<Integer> eligible_machines;
    public List<Double> processing_times;

    public Operation(int operation_id,  List<Integer> eligible_machines, List<Double> processing_times){
        this.operation_id=operation_id;
        this.eligible_machines=eligible_machines;
        this.processing_times=processing_times;
    }
}
