package bin.nt.plus.music.theme

enum class TileKind(val light: Int, val dark: Int) {

    FOLDER(0x00000000, 0xFFE2E2E1.toInt()),

    APK(0xFF40AD3E.toInt(), 0xFF81AA62.toInt()),

    APKS(0xFF795548.toInt(), 0xFFA26E5B.toInt()),

    ARCHIVE(0xFF795548.toInt(), 0xFFA26E5B.toInt()),

    AUDIO(0xFFE53935.toInt(), 0xFFC46459.toInt()),

    VIDEO(0xFFFB8C00.toInt(), 0xFFCC9752.toInt()),

    IMAGE(0xFF39A1A2.toInt(), 0xFF57AAAA.toInt()),

    TEXT(0xFF3860AF.toInt(), 0xFF587DC8.toInt()),

    DEX(0xFF5F9EA0.toInt(), 0xFF5E9E9F.toInt()),

    ARSC(0xFFD9A342.toInt(), 0xFFB49453.toInt()),

    DATABASE(0xFF9960AD.toInt(), 0xFFAC8EBA.toInt()),

    CLASS(0xFF5E819E.toInt(), 0xFF548DC4.toInt()),

    FONT(0xFF3F51B5.toInt(), 0xFF8574BE.toInt()),

    KEY(0xFF6D9B00.toInt(), 0xFF81A12E.toInt()),

    HTML(0xFF2083BD.toInt(), 0xFF58A4D2.toInt()),

    MTP(0xFF33A597.toInt(), 0xFF79B1A0.toInt()),

    PPT(0xFFD65D55.toInt(), 0xFFE88461.toInt()),

    PDF(0xFFD81E06.toInt(), 0xFFDA6360.toInt()),

    BINARY(0xFF607D8B.toInt(), 0xFF607D8D.toInt()),
    ;

    companion object {
        fun lightOf(kind: TileKind): Int = kind.light

        fun darkOf(kind: TileKind): Int = kind.dark

        val FOLDER_GLYPH_ON_LIGHT: Int = 0xFF4B4B4B.toInt()
    }
}
