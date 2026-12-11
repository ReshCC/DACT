package FJSP_MODEL;

import java.util.List;

public class Problem {

    public List<Machine> machines;
    public List<Job> jobs;

    public List<Operation> operations;

    public Problem(List<Machine> machines, List<Job> jobs, List<Operation> operations){
        this.machines=machines;
        this.jobs=jobs;
        this.operations=operations;
    }
}
