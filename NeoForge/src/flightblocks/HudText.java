package flightblocks;

import net.minecraft.client.Minecraft;

/** SBW 0.8.9.2 draws a few labels as literals outside the language files. */
public final class HudText {
    private HudText() {}

    public static String localize(String text) {
        Minecraft client=Minecraft.getInstance();
        if (client.player==null || !(client.player.getVehicle() instanceof FlightPlane)
                || !"ru_ru".equals(client.getLanguageManager().getSelected())) return text;
        return russian(text);
    }

    static String russian(String text) {
        return switch (text) {
            case "TGT" -> "ЦЕЛЬ";
            case "NO POWER!" -> "НЕТ ПИТАНИЯ";
            case "LOW POWER" -> "МАЛО ЭНЕРГИИ";
            default -> {
                if (text.endsWith("km/h")) yield text.substring(0,text.length()-4)+"км/ч";
                if (text.endsWith("KM/H")) yield text.substring(0,text.length()-4)+"КМ/Ч";
                if (text.endsWith("m/s")) yield text.substring(0,text.length()-3)+"м/с";
                if (text.endsWith("m") && text.length()>1 && Character.isDigit(text.charAt(text.length()-2)))
                    yield text.substring(0,text.length()-1)+"м";
                yield text;
            }
        };
    }
}
