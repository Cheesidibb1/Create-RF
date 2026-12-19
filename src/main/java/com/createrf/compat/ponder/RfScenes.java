package com.createrf.compat.ponder;

import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import com.createrf.registry.ModRegistry;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Ponder storyboards. Every text(...) literal must stay on ONE line with plain quotes: tools/gen_assets.py reads this
 * file to build the matching lang entries (keys are createrf.ponder.&lt;sceneId&gt;.header / text_N in call order).
 */
public final class RfScenes {
    private RfScenes() {}

    private static void show(SceneBuilder s, SceneBuildingUtil u, int x, int y, int z) {
        s.world().showSection(u.select().position(x, y, z), Direction.DOWN);
    }

    public static void radio(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("radio", "The Portable Radio");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();
        scene.idle(5);
        BlockPos radio = util.grid().at(3, 1, 3);
        show(scene, util, 3, 1, 3);
        scene.idle(10);
        scene.overlay().showText(80).text("The radio is a one block transceiver. Transmitting costs FE, so connect power or charge it first.").pointAt(util.vector().topOf(radio)).placeNearTarget();
        scene.idle(90);
        scene.overlay().showControls(util.vector().blockSurface(radio, Direction.SOUTH), Pointing.RIGHT, 50).rightClick();
        scene.idle(10);
        scene.overlay().showText(90).text("Right-click to open the front panel. Enter a frequency, pick a mode and power, type a message and press Transmit.").pointAt(util.vector().blockSurface(radio, Direction.SOUTH)).placeNearTarget();
        scene.idle(100);
        scene.addKeyframe();
        scene.overlay().showControls(util.vector().topOf(radio), Pointing.DOWN, 50).rightClick().whileSneaking();
        scene.idle(10);
        scene.overlay().showText(90).text("Sneak and right-click with an empty hand to pack the radio up. Its tuning and battery travel with the item.").pointAt(util.vector().topOf(radio)).placeNearTarget();
        scene.idle(100);
        scene.addKeyframe();
        scene.world().showSection(util.select().fromTo(4, 1, 3, 6, 1, 3), Direction.WEST);
        scene.idle(20);
        scene.world().modifyBlock(util.grid().at(6, 1, 3), st -> st.setValue(BlockStateProperties.LIT, true), false);
        scene.overlay().showText(90).text("A comparator reads the strength of the last signal received, so a radio can trigger redstone.").pointAt(util.vector().topOf(4, 1, 3)).placeNearTarget();
        scene.idle(100);
        scene.overlay().showText(90).text("With no antenna it uses a built-in half metre whip. Attach real antenna blocks to its faces for range and gain.").colored(PonderPalette.BLUE).pointAt(util.vector().topOf(radio)).placeNearTarget();
        scene.idle(100);
        scene.overlay().showText(100).text("With Create installed, an Alternator turns shaft rotation into FE for any radio touching it: 2 FE per tick per RPM at 4 stress units per RPM.").colored(PonderPalette.GREEN).pointAt(util.vector().topOf(radio)).placeNearTarget();
        scene.idle(110);
        scene.markAsFinished();
    }

    public static void antennaBasics(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("antenna_basics", "Building a Mast Antenna");
        scene.configureBasePlate(0, 0, 9);
        scene.showBasePlate();
        scene.idle(5);
        show(scene, util, 1, 1, 4);
        scene.idle(10);
        scene.overlay().showText(70).text("Antenna parts connect to a radio, and to each other, by touching faces.").pointAt(util.vector().topOf(1, 1, 4)).placeNearTarget();
        scene.idle(80);
        scene.world().showSection(util.select().fromTo(2, 1, 4, 3, 1, 4), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(80).text("Coax feedline carries the signal to an antenna placed away from the radio. Each block loses a little, more at higher frequencies.").pointAt(util.vector().topOf(3, 1, 4)).placeNearTarget();
        scene.idle(90);
        scene.addKeyframe();
        show(scene, util, 4, 1, 4);
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(4, 2, 4, 4, 5, 4), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(90).text("Stacked masts form a quarter-wave monopole. It resonates where its height is a quarter of the wavelength: f = 0.95 c / 4L.").pointAt(util.vector().topOf(4, 5, 4)).placeNearTarget();
        scene.idle(100);
        scene.overlay().showText(80).text("Taller means a lower frequency. Four blocks of mast resonate near 18 MHz, forty blocks near 1.8 MHz.").colored(PonderPalette.BLUE).pointAt(util.vector().centerOf(4, 3, 4)).placeNearTarget();
        scene.idle(90);
        scene.addKeyframe();
        scene.world().showSection(util.select().fromTo(4, 6, 4, 4, 7, 4), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(90).text("A loading coil adds about a block of electrical length without the height, but it narrows the bandwidth and costs a little loss.").pointAt(util.vector().topOf(4, 6, 4)).placeNearTarget();
        scene.idle(100);
        scene.addKeyframe();
        scene.world().showSection(util.select().position(4, 1, 3), Direction.EAST);
        scene.world().showSection(util.select().position(4, 1, 5), Direction.WEST);
        scene.world().showSection(util.select().position(5, 1, 4), Direction.WEST);
        scene.idle(20);
        scene.overlay().showText(90).text("Ground radials complete the ground plane. Without them a monopole loses several dB and radiates poorly at low angles.").pointAt(util.vector().topOf(5, 1, 4)).placeNearTarget();
        scene.idle(100);
        scene.overlay().showText(90).text("Right-click the tuner to open its panel, see the antenna's response and trim the resonance up or down.").colored(PonderPalette.GREEN).pointAt(util.vector().topOf(4, 1, 4)).placeNearTarget();
        scene.idle(100);
        scene.markAsFinished();
    }

    public static void yagi(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("yagi", "Yagi Beam Antenna");
        scene.configureBasePlate(0, 0, 9);
        scene.showBasePlate();
        scene.idle(5);
        show(scene, util, 4, 1, 2);
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(4, 2, 2, 4, 2, 6), Direction.DOWN);
        scene.idle(25);
        scene.overlay().showText(90).text("Elements in a row that face the same way work as one Yagi. Touch the first element to the radio.").pointAt(util.vector().topOf(4, 2, 2)).placeNearTarget();
        scene.idle(100);
        scene.overlay().showText(90).text("The element's facing is the direction the beam points. Signals from behind are cut by the front to back ratio, up to 28 dB.").pointAt(util.vector().topOf(4, 2, 6)).placeNearTarget();
        scene.idle(100);
        scene.addKeyframe();
        scene.overlay().showText(90).text("More elements mean more gain: about 2.15 + 3.4 log2(n) dBi. Five elements give around 10 dBi with a narrow forward lobe.").colored(PonderPalette.BLUE).pointAt(util.vector().topOf(4, 2, 4)).placeNearTarget();
        scene.idle(100);
        scene.addKeyframe();
        scene.overlay().showControls(util.vector().topOf(4, 2, 4), Pointing.DOWN, 50).rightClick();
        scene.idle(10);
        scene.overlay().showText(100).text("Right-click an element to lengthen it, sneak to shorten. Resonance is 0.95 c / 2L, so a one metre element suits about 142 MHz.").pointAt(util.vector().topOf(4, 2, 4)).placeNearTarget();
        scene.idle(110);
        scene.overlay().showText(90).text("The row resonates at its average element length and has a narrow band. Use a tuner in the chain to fine tune it.").pointAt(util.vector().topOf(4, 2, 3)).placeNearTarget();
        scene.idle(100);
        scene.markAsFinished();
    }

    public static void dish(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("dish", "Dish Antennas");
        scene.configureBasePlate(0, 0, 9);
        scene.showBasePlate();
        scene.idle(5);
        show(scene, util, 4, 1, 4);
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(3, 2, 4, 5, 4, 4), Direction.DOWN);
        scene.idle(25);
        scene.overlay().showText(90).text("Panels that touch merge into a single parabolic reflector. The radio only needs to touch one of them.").pointAt(util.vector().topOf(4, 4, 4)).placeNearTarget();
        scene.idle(100);
        scene.overlay().showText(100).text("Gain is 0.55 (pi D / wavelength)^2. These nine panels form a 3.4 m dish: about 48 dBi at 10 GHz but only 28 dBi at 1 GHz.").colored(PonderPalette.BLUE).pointAt(util.vector().centerOf(4, 3, 4)).placeNearTarget();
        scene.idle(110);
        scene.addKeyframe();
        scene.overlay().showText(90).text("The beam is a narrow pencil, under one degree here. Aim the dish at the other station or the link fails.").pointAt(util.vector().blockSurface(util.grid().at(4, 3, 4), Direction.SOUTH)).placeNearTarget();
        scene.idle(100);
        scene.overlay().showControls(util.vector().topOf(4, 4, 4), Pointing.DOWN, 50).rightClick().whileSneaking();
        scene.idle(10);
        scene.overlay().showText(90).text("Sneak and right-click a panel to cycle which way it faces. On a ship or contraption the beam turns with it.").pointAt(util.vector().topOf(4, 4, 4)).placeNearTarget();
        scene.idle(100);
        scene.overlay().showText(90).text("Below a few hundred MHz a dish this size cannot focus, so use a Yagi or mast there.").colored(PonderPalette.RED).pointAt(util.vector().centerOf(4, 3, 4)).placeNearTarget();
        scene.idle(100);
        scene.markAsFinished();
    }

    public static void moreAntennas(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("more_antennas", "Helix, Discone, Loop and Patch");
        scene.configureBasePlate(0, 0, 11);
        scene.showBasePlate();
        scene.idle(5);
        show(scene, util, 5, 1, 5);
        scene.idle(15);
        scene.world().showSection(util.select().position(5, 1, 6), Direction.NORTH);
        scene.idle(20);
        scene.overlay().showText(100).text("The helix is a wideband, circularly polarised beam. Each turn adds gain: G = 15 N (C / wavelength)^2 (S / wavelength). It works over about 1.6 to 1 in frequency around c / circumference.").pointAt(util.vector().topOf(5, 1, 6)).placeNearTarget();
        scene.idle(110);
        scene.addKeyframe();
        scene.world().showSection(util.select().position(6, 1, 5), Direction.WEST);
        scene.idle(20);
        scene.overlay().showText(100).text("The discone is a compact omnidirectional antenna that works across a ten to one range, from c / 4H upward. It suits scanning and an all round base station.").pointAt(util.vector().topOf(6, 1, 5)).placeNearTarget();
        scene.idle(110);
        scene.addKeyframe();
        scene.world().showSection(util.select().position(4, 1, 5), Direction.EAST);
        scene.idle(20);
        scene.overlay().showControls(util.vector().topOf(4, 1, 5), Pointing.DOWN, 50).rightClick();
        scene.idle(10);
        scene.overlay().showText(100).text("The magnetic loop is tiny and very narrow. Right-click to turn its capacitor, from 3 MHz upward. It has a figure eight pattern with nulls along its axis, which rejects noise on HF.").pointAt(util.vector().topOf(4, 1, 5)).placeNearTarget();
        scene.idle(110);
        scene.addKeyframe();
        scene.world().showSection(util.select().position(5, 1, 4), Direction.SOUTH);
        scene.idle(20);
        scene.overlay().showControls(util.vector().topOf(5, 1, 4), Pointing.DOWN, 50).rightClick();
        scene.idle(10);
        scene.overlay().showText(100).text("The patch panel is a flat UHF and microwave antenna with a wide beam. Right-click to change its size and resonance. Panels in a group add 3 dB each time their number doubles.").colored(PonderPalette.BLUE).pointAt(util.vector().topOf(5, 1, 4)).placeNearTarget();
        scene.idle(110);
        scene.overlay().showText(90).text("Open the antenna tuner to see every antenna's response, and use the spectrum analyzer on a directional one to show its beam in the world.").colored(PonderPalette.GREEN).pointAt(util.vector().topOf(5, 1, 5)).placeNearTarget();
        scene.idle(100);
        scene.markAsFinished();
    }

    public static void nodeEditor(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("node_editor", "The Node Programmer");
        scene.configureBasePlate(0, 0, 9);
        scene.showBasePlate();
        scene.idle(5);
        show(scene, util, 4, 1, 4);
        scene.world().showSection(util.select().fromTo(3, 2, 4, 5, 4, 4), Direction.DOWN);
        scene.world().showSection(util.select().position(7, 1, 4), Direction.WEST);
        scene.idle(25);
        scene.overlay().showText(90).text("Writing CC: Tweaked code by hand is slow. The Node Programmer is a visual editor that writes the Lua for you. Use the item, or press N anywhere.").pointAt(util.vector().topOf(7, 1, 4)).placeNearTarget();
        scene.idle(100);
        scene.addKeyframe();
        scene.overlay().showText(100).text("Pick nodes from the palette on the left. White pins carry the flow of the program; coloured pins carry numbers, text, true or false, and tables. Drag from an output pin to an input pin to wire them.").pointAt(util.vector().centerOf(4, 2, 4)).placeNearTarget();
        scene.idle(110);
        scene.overlay().showText(100).text("Click the value beside an unwired input to type a constant. Frequencies accept 146.52M, 7.1k or 9.4G. Right-click a pin to unwire it, or a node's title bar to delete the node.").colored(PonderPalette.BLUE).pointAt(util.vector().centerOf(4, 2, 4)).placeNearTarget();
        scene.idle(110);
        scene.addKeyframe();
        scene.overlay().showText(100).text("The Lua on the right updates as you build. Press Send to PC, open a computer beside the radio, run edit radar, paste the short line with Ctrl+V and save. It always runs the latest program you sent. Save keeps the graph on disk.").pointAt(util.vector().topOf(7, 1, 4)).placeNearTarget();
        scene.idle(110);
        scene.overlay().showText(100).text("The Example button loads working graphs: a message logger, a radar sweep logger that uses the dish, and a band scanner that finds the strongest signal.").colored(PonderPalette.GREEN).pointAt(util.vector().topOf(4, 1, 4)).placeNearTarget();
        scene.idle(110);
        scene.markAsFinished();
    }

    public static void tuner(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("tuner", "The Antenna Tuner");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();
        scene.idle(5);
        show(scene, util, 2, 1, 3);
        show(scene, util, 3, 1, 3);
        scene.idle(5);
        scene.world().showSection(util.select().fromTo(3, 2, 3, 3, 5, 3), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(80).text("Place a tuner anywhere in an antenna chain. It touches the parts on either side, so it joins the whole antenna together.").pointAt(util.vector().topOf(3, 1, 3)).placeNearTarget();
        scene.idle(90);
        scene.overlay().showControls(util.vector().topOf(3, 1, 3), Pointing.DOWN, 50).rightClick();
        scene.idle(10);
        scene.overlay().showText(100).text("Right-click it to open the panel. The graph shows the gain of everything connected, from low to high frequency. Hover for exact values.").pointAt(util.vector().topOf(3, 1, 3)).placeNearTarget();
        scene.idle(110);
        scene.addKeyframe();
        scene.overlay().showText(100).text("Orange lines mark resonances. Use the plus and minus buttons to trim the resonance by up to 30 percent and watch the peak slide.").colored(PonderPalette.GREEN).pointAt(util.vector().topOf(3, 3, 3)).placeNearTarget();
        scene.idle(110);
        scene.overlay().showText(90).text("Peak the curve on your operating frequency. Off resonance, mismatch loss eats the signal. The text below the graph describes every antenna found.").pointAt(util.vector().topOf(3, 5, 3)).placeNearTarget();
        scene.idle(100);
        scene.markAsFinished();
    }

    public static void walkie(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("walkie", "Walkie-Talkie");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();
        scene.idle(5);
        scene.world().showSection(util.select().fromTo(3, 1, 3, 3, 4, 3), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(90).text("The walkie-talkie is a handheld radio with a short whip and an FE battery. Right-click it to tune frequency, mode, power and callsign.").pointAt(util.vector().topOf(3, 1, 3)).placeNearTarget();
        scene.idle(100);
        scene.overlay().showText(90).text("Press V to open the push-to-talk line, type your message and press Enter. Sneak and right-click to mute or unmute the receiver.").pointAt(util.vector().topOf(3, 1, 3)).placeNearTarget();
        scene.idle(100);
        scene.addKeyframe();
        scene.overlay().showText(100).text("Radios only hear each other on the same frequency and mode. A distant message arrives weaker and garbles as it nears the noise.").colored(PonderPalette.BLUE).pointAt(util.vector().topOf(3, 4, 3)).placeNearTarget();
        scene.idle(110);
        scene.overlay().showText(100).text("A whip is a weak antenna. For range, talk to a base station with a tall mast or a Yagi, like the one shown here.").pointAt(util.vector().topOf(3, 4, 3)).placeNearTarget();
        scene.idle(110);
        scene.markAsFinished();
    }

    public static void analyzer(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("analyzer", "Spectrum Analyzer");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();
        scene.idle(5);
        scene.world().showSection(util.select().fromTo(3, 1, 3, 3, 4, 3), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(100).text("Right-click the analyzer for a trace around your walkie-talkie's frequency. Bars show received power against the noise floor.").pointAt(util.vector().topOf(3, 4, 3)).placeNearTarget();
        scene.idle(110);
        scene.overlay().showText(100).text("Sneak and right-click for a survey of every band from ELF to EHF: noise floor, how many signals, and the strongest.").pointAt(util.vector().topOf(3, 4, 3)).placeNearTarget();
        scene.idle(110);
        scene.addKeyframe();
        scene.overlay().showText(100).text("Signals show up for a few seconds after a transmission. Use the command /rf analyzer to centre it on any frequency.").colored(PonderPalette.BLUE).pointAt(util.vector().topOf(3, 1, 3)).placeNearTarget();
        scene.idle(110);
        scene.markAsFinished();
    }

    public static void link(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("link", "How Radio Waves Travel");
        scene.configureBasePlate(0, 0, 13);
        scene.showBasePlate();
        scene.idle(5);
        scene.world().showSection(util.select().fromTo(1, 1, 6, 1, 4, 6), Direction.DOWN);
        scene.world().showSection(util.select().fromTo(11, 1, 6, 11, 4, 6), Direction.DOWN);
        scene.idle(25);
        scene.world().showSection(util.select().fromTo(6, 1, 2, 6, 4, 10), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(100).text("Radio loses power to whatever it passes through. The loss comes from each block's permittivity and conductivity, not a fixed number.").pointAt(util.vector().centerOf(6, 2, 4)).placeNearTarget();
        scene.idle(110);
        scene.overlay().showText(100).text("Concrete costs several dB per block, wood and glass very little. Metal blocks it almost completely. Window gaps let signal through.").colored(PonderPalette.BLUE).pointAt(util.vector().centerOf(6, 2, 6)).placeNearTarget();
        scene.idle(110);
        scene.addKeyframe();
        scene.world().showSection(util.select().fromTo(3, 1, 11, 9, 2, 11), Direction.NORTH);
        scene.idle(20);
        scene.overlay().showText(110).text("Smooth metal, glass and water also reflect. The reflected signal adds to the direct one with its true phase, so a link can fade or strengthen as you move.").pointAt(util.vector().centerOf(6, 2, 11)).placeNearTarget();
        scene.idle(120);
        scene.overlay().showText(100).text("Low frequencies bend over hills and walls. High frequencies travel in straight lines and are blocked, and rain and cloud absorb microwaves.").colored(PonderPalette.GREEN).pointAt(util.vector().centerOf(1, 4, 6)).placeNearTarget();
        scene.idle(110);
        scene.overlay().showText(100).text("Run /rf link and /rf info to print the full link budget and each band's properties, and /rf bands for the whole spectrum.").pointAt(util.vector().centerOf(11, 4, 6)).placeNearTarget();
        scene.idle(110);
        scene.markAsFinished();
    }

    public static void diyRadar(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("diy_radar", "Build Your Own Radar");
        scene.configureBasePlate(0, 0, 9);
        scene.showBasePlate();
        scene.idle(5);
        scene.overlay().showText(70).text("There is no radar block. You build one from a radio, a dish and a computer.").pointAt(util.vector().centerOf(4, 2, 4)).placeNearTarget();
        scene.idle(60);
        show(scene, util, 4, 1, 4);
        scene.world().showSection(util.select().fromTo(3, 2, 4, 5, 4, 4), Direction.DOWN);
        scene.idle(25);
        scene.overlay().showText(90).text("A dish touching a radio gives it a beam. Set the radio to a microwave frequency; 9.4 GHz suits. Beamwidth is about 70 wavelengths over the dish diameter.").pointAt(util.vector().centerOf(4, 3, 4)).placeNearTarget();
        scene.idle(100);
        scene.addKeyframe();
        scene.world().showSection(util.select().position(7, 1, 6), Direction.WEST);
        scene.world().showSection(util.select().position(7, 1, 4), Direction.WEST);
        scene.idle(20);
        scene.overlay().showText(100).text("A CC: Tweaked computer wired to the radio calls pulse(range). It returns echoes with range, bearing, elevation, radar cross-section and signal to noise ratio.").pointAt(util.vector().topOf(7, 1, 6)).placeNearTarget();
        scene.idle(110);
        scene.addKeyframe();
        ElementLink<WorldSectionElement> rotor = scene.world().makeSectionIndependent(util.select().fromTo(3, 1, 4, 5, 4, 4));
        scene.idle(5);
        scene.world().rotateSection(rotor, 0, 360, 0, 120);
        scene.overlay().showText(110).text("A pulse only looks where the dish points, so mount the radio and dish on a rotating contraption, a Create bearing or an Aeronautics ship, and pulse as it turns.").pointAt(util.vector().centerOf(4, 3, 4)).placeNearTarget();
        scene.idle(130);
        scene.overlay().showText(110).text("Echoes come from real surfaces: terrain, entities, ships and contraptions, plus rain and cloud. Small targets disappear at long wavelengths, and rain hides weak ones.").colored(PonderPalette.BLUE).pointAt(util.vector().centerOf(4, 3, 4)).placeNearTarget();
        scene.idle(120);
        scene.overlay().showText(90).text("Each pulse costs power and the radio needs four ticks between pulses, so sweep in steps of about one beamwidth.").colored(PonderPalette.GREEN).pointAt(util.vector().topOf(4, 1, 4)).placeNearTarget();
        scene.idle(100);
        scene.markAsFinished();
    }

    public static void groundDipole(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("ground_dipole", "Ground Dipole and Ground Wire");
        scene.configureBasePlate(0, 0, 13);
        scene.showBasePlate();
        scene.idle(5);
        show(scene, util, 3, 1, 6);
        show(scene, util, 4, 1, 6);
        scene.idle(10);
        scene.overlay().showText(90).text("Below about 100 kHz a wavelength is kilometres long, so no mast fits in the world. ELF, SLF, ULF and VLF need a ground dipole instead.").pointAt(util.vector().topOf(3, 1, 6)).placeNearTarget();
        scene.idle(100);
        scene.addKeyframe();
        scene.world().showSection(util.select().position(2, 1, 6), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(90).text("A Ground Dipole Electrode is one end of a buried line. Feed it from the radio with coax, like any other antenna.").pointAt(util.vector().topOf(2, 1, 6)).placeNearTarget();
        scene.idle(100);
        scene.world().showSection(util.select().position(11, 1, 6), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(90).text("Place a second electrode as far away as you like. On their own the two electrodes do nothing; they need a Ground Wire between them.").pointAt(util.vector().topOf(11, 1, 6)).placeNearTarget();
        scene.idle(100);
        scene.addKeyframe();
        scene.overlay().showControls(util.vector().topOf(2, 1, 6), Pointing.DOWN, 40).rightClick().withItem(new ItemStack(ModRegistry.GROUND_WIRE.get()));
        scene.idle(45);
        scene.overlay().showControls(util.vector().topOf(11, 1, 6), Pointing.DOWN, 40).rightClick().withItem(new ItemStack(ModRegistry.GROUND_WIRE.get()));
        scene.idle(10);
        scene.overlay().showLine(PonderPalette.GREEN, util.vector().centerOf(2, 1, 6), util.vector().centerOf(11, 1, 6), 150);
        scene.overlay().showText(110).text("Use a Ground Wire on one electrode, then on the other. The pair is joined by a buried line as long as the real distance between them, up to 1000 km. Sneak and use it to cut the wire.").colored(PonderPalette.GREEN).pointAt(util.vector().centerOf(6, 1, 6)).placeNearTarget();
        scene.idle(120);
        scene.addKeyframe();
        scene.overlay().showText(100).text("Gain grows with the length of the line and with frequency. Several wired pairs add their lengths. Even so the antenna is electrically tiny: about minus 40 dBi at 1 km and 100 Hz. Expect weak signals and use plenty of power.").colored(PonderPalette.RED).pointAt(util.vector().centerOf(6, 1, 6)).placeNearTarget();
        scene.idle(110);
        scene.overlay().showText(100).text("It works up to about 30 kHz and gets worse above that. The signal rides the earth-ionosphere waveguide, so it carries around the world and through rock and seawater, but only a few bits a second.").colored(PonderPalette.BLUE).pointAt(util.vector().topOf(3, 1, 6)).placeNearTarget();
        scene.idle(110);
        scene.overlay().showText(90).text("Walkie-talkies cannot tune this low. Use a base radio on an ELF to VLF frequency, in CW or data mode.").pointAt(util.vector().topOf(3, 1, 6)).placeNearTarget();
        scene.idle(100);
        scene.markAsFinished();
    }
}
