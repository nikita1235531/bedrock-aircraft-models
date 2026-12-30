package flightblocks;

// Generated alongside the frame meshes by tools/trolley.py.
record CartFit(float length,float scale,float height){
    static CartFit of(Weapon w){
        if(w==null)return new CartFit(2.12f,.55f,.79f);
        return switch(w){
            case R60 -> new CartFit(1.80f,.75f,.77f);
            case R73 -> new CartFit(2.00f,.71f,.80f);
            case R27 -> new CartFit(2.36f,.68f,.83f);
            case R27ET -> new CartFit(2.37f,.68f,.83f);
            case R27ER -> new CartFit(2.39f,.68f,.83f);
            case R77 -> new CartFit(2.22f,.67f,.79f);
            case R771 -> new CartFit(2.28f,.68f,.80f);
            case AIM9 -> new CartFit(2.06f,.68f,.72f);
            case AIM9X -> new CartFit(2.09f,.68f,.72f);
            case AIM120C -> new CartFit(2.36f,.63f,.73f);
            case AIM120D -> new CartFit(2.40f,.64f,.73f);
            case RAVEN -> new CartFit(2.21f,.62f,.73f);
            case MICA -> new CartFit(2.11f,.66f,.75f);
            case MICA_EM -> new CartFit(2.16f,.66f,.75f);
            case METEOR -> new CartFit(2.42f,.64f,.76f);
            case KH25 -> new CartFit(2.32f,.53f,.81f);
            case KH29 -> new CartFit(2.46f,.56f,.83f);
            case KH31 -> new CartFit(2.52f,.58f,.84f);
            case KH59M -> new CartFit(2.58f,.59f,.85f);
            case AGM65 -> new CartFit(2.38f,.54f,.82f);
            case KAB500 -> new CartFit(2.13f,.67f,.83f);
            case KH69, STORM -> new CartFit(2.72f,.50f,.85f);
            case SCALP -> new CartFit(2.68f,.49f,.85f);
            case M9317 -> new CartFit(2.72f,.46f,.85f);
            case E57E6 -> new CartFit(2.10f,.60f,.74f);
            case M9338 -> new CartFit(2.06f,.58f,.76f);
        };
    }
}
