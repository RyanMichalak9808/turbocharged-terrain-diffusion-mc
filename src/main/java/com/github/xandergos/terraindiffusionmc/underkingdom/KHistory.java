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
                    "The sculk listens. I dropped a pin on the forty-first step and counted how long it took until the far caves went quiet. I will not write the number down.")};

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
            for (int i = 0; i < 6; i++) shelf.getItems().set(i, book(BOOKS[i]));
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
