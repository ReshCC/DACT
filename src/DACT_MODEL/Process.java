package DACT_MODEL;

import java.util.List;

public class Process {
    public int process_id;
    public List<Integer> eligible_machines;
    public String process_name;
    public int step_id;
    public String seq;
    public List<Double> processing_times;

    public Process(int process_id, String process_name, int step_id, String seq, List<Integer> eligible_machines, List<Double> processing_times){
        this.process_id=process_id;
        this.step_id=step_id;
        this.process_name=process_name;
        this.seq=seq;
        this.eligible_machines=eligible_machines;
        this.processing_times=processing_times;
    }
}
