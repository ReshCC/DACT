package DACT_MODEL;

public class Sol {
    public int jobid;
    public int oper;
    public int stepid;
    public int machID;

    public Sol(int j, int ops, int stepid, int mid) {
        this.jobid = j;
        this.oper = ops;
        this.stepid=stepid;
        this.machID= mid;
    }
}
