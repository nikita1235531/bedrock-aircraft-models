package flightblocks;

record MapPin(int x, Integer y, int z) {
    MapPin(int x, int z) {
        this(x, null, z);
    }

    static MapPin fields(String x,String y,String z){
        if(!y.isBlank())return parseXYZ(x,y,z);
        if(x.isBlank() || z.isBlank())throw new IllegalArgumentException();
        return parse(Integer.parseInt(x.strip())+" "+Integer.parseInt(z.strip()));
    }

    boolean matches(int serial,int response,int px,int pz){
        return y==null && serial==response && x==px && z==pz;
    }

    static MapPin parseXYZ(String x, String y, String z) {
        if (x.isBlank() || y.isBlank() || z.isBlank()) throw new IllegalArgumentException();
        return parse(x + " " + y + " " + z);
    }

    static MapPin parse(String text) {
        String[] parts = text.strip().split("[\\s,;]+");
        if (parts.length != 2 && parts.length != 3) throw new IllegalArgumentException();
        int x = Integer.parseInt(parts[0]);
        int z = Integer.parseInt(parts[parts.length - 1]);
        Integer y = parts.length == 3 ? Integer.valueOf(parts[1]) : null;
        if (x < -30_000_000 || x >= 30_000_000 || z < -30_000_000 || z >= 30_000_000) {
            throw new IllegalArgumentException();
        }
        return new MapPin(x, y, z);
    }

    String coordinates() {
        return y == null ? x + " " + z : x + " " + y + " " + z;
    }
}
