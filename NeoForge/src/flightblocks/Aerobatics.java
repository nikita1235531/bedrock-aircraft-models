package flightblocks;

/** Dimensionless gameplay coefficients, with velocities in blocks per tick. */
enum Aerobatics {
    MIG(1.23f,1.10f,1.16f,1.13f,.90f,1.02,1.08,111),
    FLANKER(1.06f,1.24f,1.04f,1.08f,1,1.09,1,119),
    FENCER(.76f,.72f,.80f,.74f,1.32f,.97,.85,99),
    FULLBACK(.89f,.94f,.87f,.88f,1.18f,1.03,.93,106);

    final float roll,pitch,response,yaw,drag;
    final double lift,thrust,peak;
    Aerobatics(float roll,float pitch,float response,float yaw,float drag,double lift,double thrust,double peak){
        this.roll=roll;this.pitch=pitch;this.response=response;this.yaw=yaw;this.drag=drag;
        this.lift=lift;this.thrust=thrust;this.peak=peak;
    }
}
