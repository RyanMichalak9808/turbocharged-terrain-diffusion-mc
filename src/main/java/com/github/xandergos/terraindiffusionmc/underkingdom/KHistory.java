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
            new Book("tombs", "The Names of the Eight", "Keeper of the Tombs",
                    "The greatest warriors this city had. One of them was a king.\n\nHalvard Stonehand, who struck first.\nAldric the Builder, who made a sky.\nMaera Chainwright, who hung the keep.\nBrand the Wary, who closed the wall.",
                    "Ysmay Goldhand, who paid for it.\nTorvald Deepdelver, who found the fire.\nEdda the Just, who opened the hall.\nCorwin the Last, who went to look at the dark, and did not say what he saw.",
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
    private static final Book[] EIGHT = {
            new Book("Halvard's", "Halvard Stonehand", "Keeper of the Tombs",
                    "HALVARD STONEHAND\nwho struck first\n\nHe was a quarryman until the caves came for his crew. After that he was the wall they stood behind. Sixty families followed him into the dark.",
                    "The suit is heavy and plain, edged with copper because copper was what they had. Beside it stands WALLKEEPER, his shield. It has forty-one claw marks. Whatever struck it went the other way.",
                    "MOUNTAINFALL\n\nAt the Battle of the Scaffold he jumped from the ninth plank into the middle of the swarm. Those it did not crush were found at the far end of the hall.",
                    "They offered him a crown afterwards. He asked what it weighed, laughed, and went back to work. He died in his bed at eighty-one, complaining about the noise."),
            new Book("Aldric's", "Aldric the Builder", "Keeper of the Tombs",
                    "ALDRIC THE BUILDER\nwho made a sky\n\nA king, and the only one of the eight who was crowned before he was feared. He had the dome cut out of the rock. It took thirty-one years.",
                    "The netherite is trimmed in red with the pattern of the deep silence. It is the finest suit in this room. For thirty-one years he took the night watch on the scaffold in it, alone.",
                    "LAST SILENCE\n\nOne night eleven men came up the scaffold to end the work and the king with it. The guard heard nothing. In the morning there were eleven bodies on eleven landings.",
                    "He was at his drawings when they found him, and asked for a new rug. On his last day he looked up at the dome and said: 'It is crooked.' Then he laughed, and that was all."),
            new Book("Maera's", "Maera Chainwright", "Keeper of the Tombs",
                    "MAERA CHAINWRIGHT\nwho hung the keep\n\nA ropemaker's daughter, and captain of the chain guard. She fought where nobody else could stand: on a link, over the lava.",
                    "The bright bolts on the diamond are hers. She drew them on the back of a bill for lamp oil. She was the lightest of the eight, and the suit was made so that she could climb in it.",
                    "UNDERTOW\n\nThe raiders came for the four chains with saws. She held all four in one night, running from one to the next. Those out of reach she fetched, one at a time.",
                    "In the morning three chains had no scratch, and the fourth has one. It is on the north side, as long as a hand. She was angry about it for the rest of her life."),
            new Book("Brand's", "Brand the Wary", "Keeper of the Tombs",
                    "BRAND THE WARY\nwho closed the wall\n\nHe was nineteen when something came out of the caves and the lower farms were empty in the morning. His brothers had worked there.",
                    "Netherite, warded with amethyst. He slept in it. There is a second helmet strap, because the first one wore through.",
                    "EMBERFELL\n\nThe wall took nineteen years, and until it was closed there was a gap. He stood in the gap with this axe. Those who were there say that he never needed a torch.",
                    "On the day the great gate first shut he walked along the whole wall, knocking on the stones. Then he slept for three days. He asked to be buried facing the door."),
            new Book("Ysmay's", "Ysmay Goldhand", "Keeper of the Tombs",
                    "YSMAY GOLDHAND\nwho paid for it\n\nShe sold her bow to three armies and none of them lost. The fourth army was ours, and it could not pay. She stayed.",
                    "Diamond and gold, and the gold is thin. She had the thick gold taken off and struck into coins for the widows of her company.",
                    "DAWNKEEPER\n\nIn the year of the fever wolves got into the slums. She climbed the bell tower with this bow and stayed nine nights. Every arrow burned. People said it looked like morning.",
                    "The wolves had reached her thirty times. None of the wounds lasted. The company's pay chest was full when she died. It is still handed out every spring, and nobody knows who fills it."),
            new Book("Torvald's", "Torvald Deepdelver", "Keeper of the Tombs",
                    "TORVALD DEEPDELVER\nwho found the fire\n\nFirst of the tunnel fighters. When the deep things dug toward the city, he dug toward them.",
                    "Netherite ribbed with lapis, the blue of the deep ore. The knees are polished smooth from the inside. Most of his battles were fought in tunnels too low to stand in.",
                    "STONEBREAKER\n\nThey sealed him in with a nest of them, forty days' rock on every side. He came out on the fortieth day. The smiths measured his tunnel: half a mile, straight as a word.",
                    "At the end of it was the fire. He is not in his tomb. He went to see what was under it. On quiet days the smiths hear digging."),
            new Book("Edda's", "Edda the Just", "Keeper of the Tombs",
                    "EDDA THE JUST\nwho opened the hall to the people\n\nChampion of the common court. Whoever could not fight for their own case could ask her to. She lost no duel in twenty-six years.",
                    "Diamond set with white quartz, so that nobody could say afterwards that they had not seen her standing there.",
                    "WINTERFANG\n\nA lord had sold the bread of the lower wards and sent six swords to answer for him. She drew this crossbow twice, three bolts each time. They were thawed at the forge.",
                    "The lord came to the seventh hearing himself. When he had paid she took the doors of the People's Hall off their hinges, so that no lord could close them again."),
            new Book("Corwin's", "Corwin the Last", "Keeper of the Tombs",
                    "CORWIN THE LAST\nwho went to look at the dark\n\nThe best rider the war stables ever had, and captain of the Forty. He broke eleven charges before he was thirty.",
                    "Netherite, with emerald eyes on the breast. He said that whatever was out there should see that somebody was looking back.",
                    "KINGSREACH\n\nThe last king gave him this spear and one order: ride until you find it. The gate watch wrote down the sound: a charge at full gallop, far away, for a long time. Then one horse, walking.",
                    "He put the spear in this room himself and locked the door. He never said what he had seen, but nothing has come to the gate from that side since.")};

    /** The full name of the warrior whose suit is called {@code suit}. */
    static String owner(String suit) {
        for (Book b : EIGHT) if (b.key.equals(suit)) return b.title;
        return suit;
    }

    /** A chiseled bookshelf in the royal vault with the books of two of the eight, facing a world direction. */
    static String heroes(int facing, int pair) {
        return "chiseled_bookshelf[facing=" + P.DIRS[facing & 3] + ",slot_0_occupied=true,slot_2_occupied=true]#history:eight" + pair;
    }

    /** The short names of the two warriors of a shelf, for its sign. */
    static String pair(int pair) {
        return EIGHT[pair * 2].title.split(" ")[0] + "|and|" + EIGHT[pair * 2 + 1].title.split(" ")[0];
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
            if (key.startsWith("eight")) for (int i = 0; i < 2; i++) shelf.getItems().set(i * 2, book(EIGHT[(key.charAt(5) - '0') * 2 + i]));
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
