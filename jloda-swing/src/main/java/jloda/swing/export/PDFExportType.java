/*
 * PDFExportType.java Copyright (C) 2026 Daniel H. Huson
 *
 *  (Some files contain contributions from other authors, who are then mentioned separately.)
 *
 *  This program is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, either version 3 of the License, or
 *  (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with this program.  If not, see <http://www.gnu.org/licenses/>.
 *
 */

package jloda.swing.export;


import de.erichseifert.vectorgraphics2d.VectorGraphics2D;
import de.erichseifert.vectorgraphics2d.intermediate.CommandSequence;
import de.erichseifert.vectorgraphics2d.intermediate.MutableCommandSequence;
import de.erichseifert.vectorgraphics2d.intermediate.commands.SetFontCommand;
import de.erichseifert.vectorgraphics2d.pdf.PDFProcessor;
import de.erichseifert.vectorgraphics2d.util.GraphicsUtils;
import de.erichseifert.vectorgraphics2d.util.PageSize;
import jloda.swing.util.FileFilter;
import jloda.util.Basic;
import jloda.util.FileUtils;

import javax.swing.*;
import java.awt.*;
import java.awt.datatransfer.DataFlavor;
import java.io.*;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;


/**
 * The export filetype for pdf images.
 *
 * @author huson
 * @version 2011
 */
public class PDFExportType extends SVGExportType implements ExportGraphicType {

    /**
     * the mime type of this exportfile type
     */
    private final String mimeType = "image/pdf";
    /**
     * the DataFlavor supported by this exportfile type
     */
    private final DataFlavor flavor;

    public PDFExportType() {
        flavor = new DataFlavor(mimeType + ";class=jloda.swing.export.PDFExportType", "Portable Document Format");
    }

    public String getMimeType() {
        return mimeType;
    }

    public DataFlavor getDataFlavor() {
        return flavor;
    }

    public Object getData(JPanel panel) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            stream(panel, out);
        } catch (IOException ex) {
            Basic.caught(ex);
        }
        return new ByteArrayInputStream(out.toByteArray());
    }

    /**
     * stream the image data to a given <code>ByteArrayOutputStream</code>.
     *
     * @param panel the panel which paints the image.
     * @param out   the ByteArrayOutputStream.
     */
    public static void stream(JPanel panel, OutputStream out) throws IOException {
        int width = panel.getWidth();
        int height = panel.getHeight();

        // Get the Graphics object for pdf writing


        /*
        if(true) {
            var document=new PDDocument();
            final var graphics = new PdfBoxGraphics2D(document, width, height);
            panel.paint(graphics);
            document.save(out);
            out.flush();
        }
        else
        */
        {

            final var graphics = new VectorGraphics2D();
            panel.paint(graphics);

            final var processor = new PDFProcessor(false);
            final var document = processor.getDocument(replaceLogicalFonts(graphics.getCommands()), new PageSize(width, height));
            document.writeTo(out);
            out.flush();
        }
    }

    private static final Set<String> LOGICAL_FONT_FAMILIES = Set.of(Font.DIALOG, Font.DIALOG_INPUT, Font.SANS_SERIF, Font.SERIF, Font.MONOSPACED);

    /**
     * VectorGraphics2D names each font in the PDF after the installed font that it finds to have the metrics of the
     * font drawn with. For a logical font with a style it can come up with a name that no PDF viewer knows: Java's own
     * "Dialog" for bold SansSerif, or "LucidaGrande-Italic-Derived" for italic SansSerif (both on macOS), and the viewer
     * then leaves the text out. Here each logical font is replaced by an installed face: the one VectorGraphics2D finds,
     * if it is installed, else the face of the family the plain style maps to, in the same style if the family has it,
     * else without italic, else plain. Only the font names in the PDF change, not the drawing.
     *
     * @param commands the commands recorded while painting
     * @return the same commands, with installed fonts in place of logical ones
     */
    private static CommandSequence replaceLogicalFonts(CommandSequence commands) {
        final var installed = new HashSet<String>();
        for (var font : GraphicsEnvironment.getLocalGraphicsEnvironment().getAllFonts()) {
            if (!LOGICAL_FONT_FAMILIES.contains(font.getFamily()))
                installed.add(font.getPSName());
        }
        final var replacements = new HashMap<Font, Font>();
        final var result = new MutableCommandSequence();
        for (var command : commands) {
            if (command instanceof SetFontCommand setFont && setFont.getValue() != null)
                result.add(new SetFontCommand(replacements.computeIfAbsent(setFont.getValue(), font -> getInstalledFont(font, installed))));
            else
                result.add(command);
        }
        return result;
    }

    /**
     * gets an installed face for a logical font, or the font itself, if it is not logical or there is none
     */
    private static Font getInstalledFont(Font font, Set<String> installed) {
        if (!LOGICAL_FONT_FAMILIES.contains(font.getFamily()))
            return font;
        final var physical = GraphicsUtils.getPhysicalFont(font);
        if (installed.contains(physical.getPSName()))
            return physical;
        final var family = GraphicsUtils.getPhysicalFont(font.deriveFont(Font.PLAIN)).getFamily();
        if (!LOGICAL_FONT_FAMILIES.contains(family)) {
            for (var style : new int[]{font.getStyle(), font.getStyle() & ~Font.ITALIC, Font.PLAIN}) {
                final var face = new Font(family, style, 1).deriveFont(font.getSize2D());
                if (installed.contains(face.getPSName()))
                    return face;
            }
        }
        return font;
    }

    /**
     * writes image to a stream. If scrollPane given and showWholeImage=true, draws only visible portion
     * of panel
     */
    public void stream(JPanel imagePanel, JScrollPane imageScrollPane, boolean showWholeImage, OutputStream out) throws IOException {
        final JPanel panel;
        if (showWholeImage || imageScrollPane == null)
            panel = imagePanel;
        else {
            // panel=(JPanel)((JViewport)imageScrollPane.getComponent(0)).getComponent(0) ;
            panel = ExportManager.makePanelFromScrollPane(imagePanel, imageScrollPane);
        }
        stream(panel, out);
    }

    /**
     * writes image to file. If scrollPane given and showWholeImage=true, draws only visible portion
     * of panel
     */
    public void writeToFile(File file, final JPanel imagePanel, JScrollPane imageScrollPane, boolean showWholeImage) throws IOException {
        try (OutputStream fos = new FileOutputStream(file)) {
            stream(imagePanel, imageScrollPane, showWholeImage, fos);
        }
    }

    /**
     * write the image into an pdf file.
     *
     * @param file  the file to write to.
     * @param panel the panel which paints the image.
     */
    public static void writeToFile(File file, JPanel panel) throws IOException {
        (new PDFExportType()).writeToFile(file, panel, null, false);
    }

    public boolean accept(File f) {
        if (f.isDirectory()) {
            return true;
        }
        String extension = FileUtils.getFileSuffix(f.getName());
        if (extension != null) {
            return extension.equalsIgnoreCase("pdf");
        } else {
            return false;
        }
    }

    public String getDescription() {
        return "PDF (*.pdf)";
    }

    public String toString() {
        return getDescription();
    }

    /**
     * gets the associated file filter and filename filter
     *
     * @return filename filter
     */
    public FileFilter getFileFilter() {
        return new FileFilter(getFileExtension());
    }

    public String getFileExtension() {
        return ".pdf";
    }
}
