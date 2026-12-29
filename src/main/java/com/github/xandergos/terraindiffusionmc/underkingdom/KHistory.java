package com.github.xandergos.terraindiffusionmc.underkingdom;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChiseledBookShelfBlockEntity;
import net.minecraft.world.level.block.entity.LecternBlockEntity;

import java.util.ArrayList;
import java.util.List;

/** The kingdom's own history, in books on the shelves of the keep and on lecterns where the stories happened. */
final class KHistory {
    private record Book(String key, String title, String author, String... pages) {
    }

    /** The first six stand together on every shelf of the keep's libraries. */
    private static final Book[] BOOKS = {
            new Book("first", "I. The First Pick", "Orla the Archivist",
                    "We did not come down here to rule. We came because the roof of the world above had fallen in winter after winter, and stone at least keeps its word.",
                    "Sixty families, nine picks, one mule. They followed a warm wind down a crack in the deep rock for eleven days, and on the twelfth their lamps no longer reached the other side of the dark.",
                    "Halvard Stonehand struck the wall once and listened. 'It rings,' he said. 'Here we stay.' The place where he struck is under the plaza now, and people still knock on it for luck."),
            new Book("dome", "II. The Rough Dome", "Orla the Archivist",
                    "The second king wanted a keep that touched the sky, and there was no sky. So the miners were told to make one.",
                    "They cut upward for thirty-one years. The rock was harder on the west side and fell when it pleased on the east. Whole terraces were begun and given up. More than once the plans were thrown into the lava.",
                    "At last the master of the works stood in the plaza, looked up for a long while and said: 'It is not round, it is not smooth, and it has not fallen on anybody since spring. It is good enough.' It has held ever since."),
            new Book("keep", "III. The Hanging Keep", "Orla the Archivist",
                    "What stands on the ground can be reached from the ground. So the keep does not stand.",
                    "Four chains hold it, each link as heavy as a house. The anchors go into the living rock above. On still nights you can hear them settle, and mothers tell their children it is the king, turning over in his sleep."),
            new Book("wall", "IV. The Great Wall", "Captain Brannoch",
                    "The caves are older than we are and hungrier. In the reign of the fourth king something came out of them, and in the morning the lower farms were empty.",
                    "The wall was closed in nineteen years. Its towers were carried up until they met the roof, so that nothing could climb over them, and they hold the roof up as much as they hold the dark out.",
                    "Two gates, one behind the other. When the outer one is open the inner one is watched. That is the first thing a child of this city learns."),
            new Book("forge", "V. The Great Forge", "Smith-Mother Ysolde",
                    "They dug for iron and found the fire under it. Nobody ordered a forge there. The smiths simply moved in.",
                    "Blades made in that hall have names, and so do the people who died making them. The names are cut into the stones they stand on. Read them before you touch anything."),
            new Book("tree", "VI. Older Than the Crown", "Gardener Fenn",
                    "The tree was here first. When the lamps first found it, it was already as tall as a tower, in a place where no sun had ever been.",
                    "What it lives on we do not know. Its roots go down past the dungeons; prisoners have written that they hear it drink. Every king has sworn to leave it alone, and it is the only oath none of them has broken."),
            new Book("map", "On the Drawing of This Map", "The King's Surveyor",
                    "The map on this wall shows the kingdom from the roof down: the keep in the middle, the avenue to the great gate, the quarry, the base, the villages and the outer wall.",
                    "The surveyors measured it by rope, walking. It took them two years, and they were lost for four months of it, all of them inside the slums."),
            new Book("tombs", "The Names of the Kings", "Keeper of the Tombs",
                    "Halvard Stonehand, who struck first.\nAldric the Builder, who made a sky.\nMaera Chainwright, who hung the keep.\nBrand the Wary, who closed the wall.",
                    "Ysmay Goldhand, who paid for it.\nTorvald Deepdelver, who found the fire.\nEdda the Just, who opened the hall to the people.\nCorwin the Last, who went to look at the dark, and did not say what he saw.",
                    "They lie in the order in which they stand on the avenue. Do not take their weapons. They were buried with them for a reason."),
            new Book("people", "Rights of the Hall", "Edda the Just",
                    "Whoever lives inside the wall may speak in this hall. Whoever speaks may finish. The crown listens from the third bench, like everyone else.",
                    "Matters heard this season: the smell of the smelters; the price of lamp oil; whether the tavern row may keep its bells after midnight (no); who moved the statue's hammer (nobody will say)."),
            new Book("den", "Accounts", "nobody",
                    "One lamp seller, frightened, not hurt. Paid.\nOne tax ledger, burned. Paid.\nOne captain of the wall. Refused; he waved at us.",
                    "House rules. No work in the market. No work in the gardens. Put the rug back over the hatch."),
            new Book("mage", "Observations from the Tower", "The Court Mage",
                    "There are no stars here. I built an observatory anyway. After the ninth year I understood that the crystals in the roof are not quite in the same places as when I started.",
                    "The rock listens. I dropped a pin on the forty-first step and counted how long it took until the far caves went quiet. I will not write the number down.")};

    /** One book for every suit in the royal vault, in the order in which they stand there. */
    private static final Book[] KINGS = {
            new Book("Halvard's", "Halvard Stonehand", "Keeper of the Tombs",
                    "HALVARD STONEHAND\nwho struck first\n\nHe was a quarryman before he was a king, and he never learned to sit still on a chair. He led sixty families down into the dark with nine picks and one mule.",
                    "The suit is heavy and plain. He had copper beaten into the edges because copper was what they had. The dents on the left shoulder are from the mule.",
                    "MOUNTAINFALL\n\nWith this hammer he struck the wall and heard it ring. When the first things came out of the caves, he jumped from the scaffold into the middle of them. The rest were found at the far end of the hall.",
                    "He died in his bed at eighty-one, complaining about the noise of the builders. They stopped work for one hour. He would have been furious."),
            new Book("Aldric's", "Aldric the Builder", "Keeper of the Tombs",
                    "ALDRIC THE BUILDER\nwho made a sky\n\nHe wanted a keep that touched the sky, and there was none. So he had one cut out of the rock. It took thirty-one years.",
                    "The netherite is trimmed in red with the pattern of the deep silence. It is the finest suit in this room. He wore it every day of the work, so that the miners could see from far off that he was standing under the same roof as they were.",
                    "LAST SILENCE\n\nOne night eleven men came up the scaffold to end the work and the king with it. The watch heard nothing. In the morning there were eleven bodies on eleven landings, and the king was at his drawings.",
                    "He asked to be carried out under the dome on his last day, looked up, and said: 'It is crooked.' Then he laughed, and that was all."),
            new Book("Maera's", "Maera Chainwright", "Keeper of the Tombs",
                    "MAERA CHAINWRIGHT\nwho hung the keep\n\nShe was a ropemaker's daughter. When the masters said that no foundation would hold a keep that size, she said: 'Then do not give it one.'",
                    "The bright bolts on the diamond are hers. She drew them herself, on the back of a bill for lamp oil. She was the lightest of the eight, and the suit was made so that she could climb in it.",
                    "UNDERTOW\n\nA trader from above sold it to her as a fishing spear. She used it to fetch dropped hooks and once a falling mason. Later, when raiders cut at her chains, she fetched them too, one at a time.",
                    "She hung the last link with her own hands and would not come down for two days. Her chains have never been replaced. Nobody would know how."),
            new Book("Brand's", "Brand the Wary", "Keeper of the Tombs",
                    "BRAND THE WARY\nwho closed the wall\n\nHe was nineteen when something came out of the caves and the lower farms were empty in the morning. His brothers had worked there.",
                    "Netherite, warded with amethyst. He slept in it. There is a second helmet strap, because the first one wore through.",
                    "EMBERFELL\n\nThe wall took nineteen years, and until it was closed there was a gap. He stood in the gap with this axe. Those who were there say that he never needed a torch.",
                    "On the day the great gate shut for the first time he walked along the whole wall, knocking on the stones. Then he slept for three days. He is the only king who asked to be buried facing the door."),
            new Book("Ysmay's", "Ysmay Goldhand", "Keeper of the Tombs",
                    "YSMAY GOLDHAND\nwho paid for it\n\nFour kings had built and none of them had counted. She counted. It took her a winter, and then she told the masons that they had not been paid since her grandfather's day.",
                    "Diamond and gold, and the gold is thin. She had the thick gold taken off again and struck into coins.",
                    "DAWNKEEPER\n\nIn the year of the fever she walked the slums with a lamp and this sword, for there were wolves in the lanes. People said it felt like morning when she came in. None of them had ever seen one.",
                    "When she died the treasury was full, for the first time and the last. The bankers still set out a chair for her."),
            new Book("Torvald's", "Torvald Deepdelver", "Keeper of the Tombs",
                    "TORVALD DEEPDELVER\nwho found the fire\n\nHe did not like the throne. For most of his reign the crown lay on it with a note that said: 'Below.'",
                    "Netherite ribbed with lapis, the blue of the deep ore. The knees are polished smooth from the inside.",
                    "STONEBREAKER\n\nHe was given it at his crowning and went straight down with it. In forty days he was through to the fire. The smiths measured his tunnel: three wide, three high, and straight as a word.",
                    "He is not in his tomb. He went to see what was under the fire. The lid was closed over his boots, and the smiths say that on quiet days they hear digging."),
            new Book("Edda's", "Edda the Just", "Keeper of the Tombs",
                    "EDDA THE JUST\nwho opened the hall to the people\n\nOn her first day she had the doors of the People's Hall taken off their hinges. They were hung again after a year, because of the draught.",
                    "Diamond set with white quartz, so that nobody could say afterwards that they had not seen her coming.",
                    "WINTERFANG\n\nA lord had sold the bread of the lower wards. He laughed at the sentence and drew his sword. She touched him with this spear, one time. They thawed him at the forge, and he paid it all back.",
                    "Her last judgement was in her own case. She had been wrong about a fence. She paid the fine."),
            new Book("Corwin's", "Corwin the Last", "Keeper of the Tombs",
                    "CORWIN THE LAST\nwho went to look at the dark\n\nThe best rider the war stables ever had. On still nights he heard something from the far caves that nobody else would talk about.",
                    "Netherite, with emerald eyes on the breast. He said that whatever was out there should see that somebody was looking back.",
                    "KINGSREACH\n\nForty rode out of the great gate behind him. The gate watch wrote down the sound: a charge at full gallop, far away, for a long time. Then one horse, walking.",
                    "He put the spear in this room himself and locked the door. He never said what he had seen. There has been no king since. The crown is kept clean, in case.")};

    /** The full name of the king whose suit is called {@code suit}. */
    static String owner(String suit) {
        for (Book b : KINGS) if (b.key.equals(suit)) return b.title;
        return suit;
    }

    /** A chiseled bookshelf in the royal vault with the books of two kings, facing a world direction. */
    static String kings(int facing, int pair) {
        return "chiseled_bookshelf[facing=" + P.DIRS[facing & 3] + ",slot_0_occupied=true,slot_2_occupied=true]#history:kings" + pair;
    }

    /** The short names of the two kings of a shelf, for its sign. */
    static String pair(int pair) {
        return KINGS[pair * 2].title.split(" ")[0] + "|and|" + KINGS[pair * 2 + 1].title.split(" ")[0];
    }

    private KHistory() {
    }

    /** A chiseled bookshelf full of the kingdom's history, facing a world direction. */
    static String shelf(int facing) {
        StringBuilder s = new StringBuilder("chiseled_bookshelf[facing=" + P.DIRS[facing & 3]);
        for (int i = 0; i < 6; i++) s.append(",slot_").append(i).append("_occupied=true");
        return s + "]#history:shelf";
    }

    static void fill(BlockEntity be, String key) {
        if (be instanceof ChiseledBookShelfBlockEntity shelf) {
            if (key.startsWith("kings")) for (int i = 0; i < 2; i++) shelf.getItems().set(i * 2, book(KINGS[(key.charAt(5) - '0') * 2 + i]));
            else for (int i = 0; i < 6; i++) shelf.getItems().set(i, book(BOOKS[i]));
        } else if (be instanceof LecternBlockEntity lectern) {
            for (Book b : BOOKS) if (b.key.equals(key)) lectern.setBook(book(b));
        }
    }

    private static ItemStack book(Book b) {
        List<Filterable<Component>> pages = new ArrayList<>();
        for (String p : b.pages) pages.add(Filterable.passThrough(Component.literal(p)));
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(b.title), b.author, 0, pages, true));
        return book;
    }
}
