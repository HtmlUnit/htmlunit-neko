/*
 * Copyright (c) 2002-2009 Andy Clark, Marc Guillemot
 * Copyright (c) 2017-2026 Ronald Brill
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.htmlunit.cyberneko;

import java.util.HashMap;
import java.util.Locale;

import org.htmlunit.cyberneko.util.FastHashMap;

/**
 * Collection of HTML element information.
 * This does not manage any state and therefore it is thread safe.
 * There is also an optimized but not thread save implementation
 * of the {@link HTMLElementsProvider} interface  - {@link HTMLElementsWithCache}.
 *
 * @author Andy Clark
 * @author Ahmed Ashour
 * @author Marc Guillemot
 * @author Ronald Brill
 * @author René Schwietzke
 */
public class HTMLElements implements HTMLElementsProvider {

    // element codes

    // NOTE: The element codes *must* start with 0 and increment in
    //       sequence. The parent and closes references depends on
    //       this assumption. -Ac

    /** Element code of {@code <a>}. */
    public static final short A = 0;
    /** Element code of {@code <abbr>}. */
    public static final short ABBR = A + 1;
    /** Element code of {@code <acronym>}. */
    public static final short ACRONYM = ABBR + 1;
    /** Element code of {@code <address>}. */
    public static final short ADDRESS = ACRONYM + 1;
    /** Element code of {@code <applet>}. */
    public static final short APPLET = ADDRESS + 1;
    /** Element code of {@code <area>}. */
    public static final short AREA = APPLET + 1;
    /** Element code of {@code <article>}. */
    public static final short ARTICLE = AREA + 1;
    /** Element code of {@code <aside>}. */
    public static final short ASIDE = ARTICLE + 1;
    /** Element code of {@code <audio>}. */
    public static final short AUDIO = ASIDE + 1;
    /** Element code of {@code <b>}. */
    public static final short B = AUDIO + 1;
    /** Element code of {@code <base>}. */
    public static final short BASE = B + 1;
    /** Element code of {@code <basefont>}. */
    public static final short BASEFONT = BASE + 1;
    /** Element code of {@code <bdi>}. */
    public static final short BDI = BASEFONT + 1;
    /** Element code of {@code <bdo>}. */
    public static final short BDO = BDI + 1;
    /** Element code of {@code <bgsound>}. */
    public static final short BGSOUND = BDO + 1;
    /** Element code of {@code <big>}. */
    public static final short BIG = BGSOUND + 1;
    /** Element code of {@code <blockquote>}. */
    public static final short BLOCKQUOTE = BIG + 1;
    /** Element code of {@code <body>}. */
    public static final short BODY = BLOCKQUOTE + 1;
    /** Element code of {@code <br>}. */
    public static final short BR = BODY + 1;
    /** Element code of {@code <button>}. */
    public static final short BUTTON = BR + 1;
    /** Element code of {@code <canvas>}. */
    public static final short CANVAS = BUTTON + 1;
    /** Element code of {@code <caption>}. */
    public static final short CAPTION = CANVAS + 1;
    /** Element code of {@code <center>}. */
    public static final short CENTER = CAPTION + 1;
    /** Element code of {@code <cite>}. */
    public static final short CITE = CENTER + 1;
    /** Element code of {@code <code>}. */
    public static final short CODE = CITE + 1;
    /** Element code of {@code <col>}. */
    public static final short COL = CODE + 1;
    /** Element code of {@code <colgroup>}. */
    public static final short COLGROUP = COL + 1;
    /** Element code of {@code <data>}. */
    public static final short DATA = COLGROUP + 1;
    /** Element code of {@code <datalist>}. */
    public static final short DATALIST = DATA + 1;
    /** Element code of {@code <del>}. */
    public static final short DEL = DATALIST + 1;
    /** Element code of {@code <details>}. */
    public static final short DETAILS = DEL + 1;
    /** Element code of {@code <dfn>}. */
    public static final short DFN = DETAILS + 1;
    /** Element code of {@code <dialog>}. */
    public static final short DIALOG = DFN + 1;
    /** Element code of {@code <dir>}. */
    public static final short DIR = DIALOG + 1;
    /** Element code of {@code <div>}. */
    public static final short DIV = DIR + 1;
    /** Element code of {@code <dd>}. */
    public static final short DD = DIV + 1;
    /** Element code of {@code <dl>}. */
    public static final short DL = DD + 1;
    /** Element code of {@code <dt>}. */
    public static final short DT = DL + 1;
    /** Element code of {@code <em>}. */
    public static final short EM = DT + 1;
    /** Element code of {@code <embed>}. */
    public static final short EMBED = EM + 1;
    /** Element code of {@code <fieldset>}. */
    public static final short FIELDSET = EMBED + 1;
    /** Element code of {@code <figcaption>}. */
    public static final short FIGCAPTION = FIELDSET + 1;
    /** Element code of {@code <figure>}. */
    public static final short FIGURE = FIGCAPTION + 1;
    /** Element code of {@code <font>}. */
    public static final short FONT = FIGURE + 1;
    /** Element code of {@code <footer>}. */
    public static final short FOOTER = FONT + 1;
    /** Element code of {@code <form>}. */
    public static final short FORM = FOOTER + 1;
    /** Element code of {@code <frame>}. */
    public static final short FRAME = FORM + 1;
    /** Element code of {@code <frameset>}. */
    public static final short FRAMESET = FRAME + 1;
    /** Element code of {@code <h1>}. */
    public static final short H1 = FRAMESET + 1;
    /** Element code of {@code <h2>}. */
    public static final short H2 = H1 + 1;
    /** Element code of {@code <h3>}. */
    public static final short H3 = H2 + 1;
    /** Element code of {@code <h4>}. */
    public static final short H4 = H3 + 1;
    /** Element code of {@code <h5>}. */
    public static final short H5 = H4 + 1;
    /** Element code of {@code <h6>}. */
    public static final short H6 = H5 + 1;
    /** Element code of {@code <head>}. */
    public static final short HEAD = H6 + 1;
    /** Element code of {@code <header>}. */
    public static final short HEADER = HEAD + 1;
    /** Element code of {@code <hgroup>}. */
    public static final short HGROUP = HEADER + 1;
    /** Element code of {@code <hr>}. */
    public static final short HR = HGROUP + 1;
    /** Element code of {@code <html>}. */
    public static final short HTML = HR + 1;
    /** Element code of {@code <i>}. */
    public static final short I = HTML + 1;
    /** Element code of {@code <iframe>}. */
    public static final short IFRAME = I + 1;
    /** Element code of {@code <img>}. */
    public static final short IMG = IFRAME + 1;
    /** Element code of {@code <image>}. */
    public static final short IMAGE = IMG + 1;
    /** Element code of {@code <input>}. */
    public static final short INPUT = IMAGE + 1;
    /** Element code of {@code <ins>}. */
    public static final short INS = INPUT + 1;
    /** Element code of {@code <kbd>}. */
    public static final short KBD = INS + 1;
    /** Element code of {@code <keygen>}. */
    public static final short KEYGEN = KBD + 1;
    /** Element code of {@code <label>}. */
    public static final short LABEL = KEYGEN + 1;
    /** Element code of {@code <legend>}. */
    public static final short LEGEND = LABEL + 1;
    /** Element code of {@code <li>}. */
    public static final short LI = LEGEND + 1;
    /** Element code of {@code <link>}. */
    public static final short LINK = LI + 1;
    /** Element code of {@code <listing>}. */
    public static final short LISTING = LINK + 1;
    /** Element code of {@code <main>}. */
    public static final short MAIN = LISTING + 1;
    /** Element code of {@code <map>}. */
    public static final short MAP = MAIN + 1;
    /** Element code of {@code <mark>}. */
    public static final short MARK = MAP + 1;
    /** Element code of {@code <marquee>}. */
    public static final short MARQUEE = MARK + 1;
    /** Element code of {@code <menu>}. */
    public static final short MENU = MARQUEE + 1;
    /** Element code of {@code <meta>}. */
    public static final short META = MENU + 1;
    /** Element code of {@code <meter>}. */
    public static final short METER = META + 1;
    /** Element code of {@code <nav>}. */
    public static final short NAV = METER + 1;
    /** Element code of {@code <nobr>}. */
    public static final short NOBR = NAV + 1;
    /** Element code of {@code <noembed>}. */
    public static final short NOEMBED = NOBR + 1;
    /** Element code of {@code <noframes>}. */
    public static final short NOFRAMES = NOEMBED + 1;
    /** Element code of {@code <noscript>}. */
    public static final short NOSCRIPT = NOFRAMES + 1;
    /** Element code of {@code <object>}. */
    public static final short OBJECT = NOSCRIPT + 1;
    /** Element code of {@code <ol>}. */
    public static final short OL = OBJECT + 1;
    /** Element code of {@code <optgroup>}. */
    public static final short OPTGROUP = OL + 1;
    /** Element code of {@code <option>}. */
    public static final short OPTION = OPTGROUP + 1;
    /** Element code of {@code <p>}. */
    public static final short P = OPTION + 1;
    /** Element code of {@code <param>}. */
    public static final short PARAM = P + 1;
    /** Element code of {@code <picture>}. */
    public static final short PICTURE = PARAM + 1;
    /** Element code of {@code <plaintext>}. */
    public static final short PLAINTEXT = PICTURE + 1;
    /** Element code of {@code <pre>}. */
    public static final short PRE = PLAINTEXT + 1;
    /** Element code of {@code <progress>}. */
    public static final short PROGRESS = PRE + 1;
    /** Element code of {@code <q>}. */
    public static final short Q = PROGRESS + 1;
    /** Element code of {@code <rb>}. */
    public static final short RB = Q + 1;
    /** Element code of {@code <rbc>}. */
    public static final short RBC = RB + 1;
    /** Element code of {@code <rp>}. */
    public static final short RP = RBC + 1;
    /** Element code of {@code <rt>}. */
    public static final short RT = RP + 1;
    /** Element code of {@code <rtc>}. */
    public static final short RTC = RT + 1;
    /** Element code of {@code <ruby>}. */
    public static final short RUBY = RTC + 1;
    /** Element code of {@code <s>}. */
    public static final short S = RUBY + 1;
    /** Element code of {@code <samp>}. */
    public static final short SAMP = S + 1;
    /** Element code of {@code <script>}. */
    public static final short SCRIPT = SAMP + 1;
    /** Element code of {@code <section>}. */
    public static final short SECTION = SCRIPT + 1;
    /** Element code of {@code <select>}. */
    public static final short SELECT = SECTION + 1;
    /** Element code of {@code <slot>}. */
    public static final short SLOT = SELECT + 1;
    /** Element code of {@code <small>}. */
    public static final short SMALL = SLOT + 1;
    /** Element code of {@code <source>}. */
    public static final short SOURCE = SMALL + 1;
    /** Element code of {@code <span>}. */
    public static final short SPAN = SOURCE + 1;
    /** Element code of {@code <strike>}. */
    public static final short STRIKE = SPAN + 1;
    /** Element code of {@code <strong>}. */
    public static final short STRONG = STRIKE + 1;
    /** Element code of {@code <style>}. */
    public static final short STYLE = STRONG + 1;
    /** Element code of {@code <sub>}. */
    public static final short SUB = STYLE + 1;
    /** Element code of {@code <summary>}. */
    public static final short SUMMARY = SUB + 1;
    /** Element code of {@code <sup>}. */
    public static final short SUP = SUMMARY + 1;
    /** Element code of {@code <svg>}. */
    public static final short SVG = SUP + 1;
    /** Element code of {@code <table>}. */
    public static final short TABLE = SVG + 1;
    /** Element code of {@code <tbody>}. */
    public static final short TBODY = TABLE + 1;
    /** Element code of {@code <td>}. */
    public static final short TD = TBODY + 1;
    /** Element code of {@code <template>}. */
    public static final short TEMPLATE = TD + 1;
    /** Element code of {@code <textarea>}. */
    public static final short TEXTAREA = TEMPLATE + 1;
    /** Element code of {@code <tfoot>}. */
    public static final short TFOOT = TEXTAREA + 1;
    /** Element code of {@code <th>}. */
    public static final short TH = TFOOT + 1;
    /** Element code of {@code <thead>}. */
    public static final short THEAD = TH + 1;
    /** Element code of {@code <time>}. */
    public static final short TIME = THEAD + 1;
    /** Element code of {@code <title>}. */
    public static final short TITLE = TIME + 1;
    /** Element code of {@code <tr>}. */
    public static final short TR = TITLE + 1;
    /** Element code of {@code <track>}. */
    public static final short TRACK = TR + 1;
    /** Element code of {@code <tt>}. */
    public static final short TT = TRACK + 1;
    /** Element code of {@code <output>}. */
    public static final short OUTPUT = TT + 1;
    /** Element code of {@code <u>}. */
    public static final short U = OUTPUT + 1;
    /** Element code of {@code <ul>}. */
    public static final short UL = U + 1;
    /** Element code of {@code <var>}. */
    public static final short VAR = UL + 1;
    /** Element code of {@code <video>}. */
    public static final short VIDEO = VAR + 1;
    /** Element code of {@code <wbr>}. */
    public static final short WBR = VIDEO + 1;
    /** Element code of {@code <xmp>}. */
    public static final short XMP = WBR + 1;
    /** Element code of {@code <search>}. */
    public static final short SEARCH = XMP + 1;
    /** Element code of an element that is not known to the parser. */
    public static final short UNKNOWN = SEARCH + 1;

    // information

    // shared immutable defaults, copied on write when setElement() is called
    private static final Element DEFAULT_NO_SUCH_ELEMENT =
            new Element(UNKNOWN, "", Element.CONTAINER, new short[]{BODY}, null);
    private static final Element[] DEFAULT_ELEMENTS_BY_CODE;
    private static final FastHashMap<String, Element> DEFAULT_ELEMENTS_BY_NAME;

    /** No such element. */
    public final Element NO_SUCH_ELEMENT;

    private volatile Element noSuchElement_ = DEFAULT_NO_SUCH_ELEMENT;

    // lazily initialized only when setElement() is called
    private HashMap<String, Element> elementsByNameForReference_;

    // this is an optimized version which will be later queried
    volatile FastHashMap<String, Element> elementsByName_;

    static {
        final Element[][] elementsArray = new Element[26][];
        // <!ENTITY % heading "H1|H2|H3|H4|H5|H6">
        // <!ENTITY % fontstyle "TT | I | B | BIG | SMALL">
        // <!ENTITY % phrase "EM | STRONG | DFN | CODE | SAMP | KBD | VAR | CITE | ABBR | ACRONYM" >
        // <!ENTITY % special "A | IMG | OBJECT | BR | SCRIPT | MAP | Q | SUB | SUP | SPAN | BDO">
        // <!ENTITY % formctrl "INPUT | SELECT | TEXTAREA | LABEL | BUTTON">
        // <!ENTITY % inline "#PCDATA | %fontstyle; | %phrase; | %special; | %formctrl;">
        // <!ENTITY % block "P | %heading; | %list; | %preformatted; | DL | DIV
        //                     | NOSCRIPT | BLOCKQUOTE | FORM | HR | TABLE | FIELDSET | ADDRESS">
        // <!ENTITY % flow "%block; | %inline;">

        // initialize array of element information
        elementsArray['A' - 'A'] = new Element[] {
            // A - - (%inline;)* -(A)
            new Element(A, "A", Element.CONTAINER | Element.FORMATTING, BODY, new short[] {A}),
            // ABBR - - (%inline;)*
            new Element(ABBR, "ABBR", Element.INLINE, BODY, null),
            // ACRONYM - - (%inline;)*
            new Element(ACRONYM, "ACRONYM", Element.INLINE, BODY, null),
            // ADDRESS - - (%inline;)*
            new Element(ADDRESS, "ADDRESS", Element.BLOCK | Element.HTML5_SPECIAL, BODY, new short[] {P}),
            // APPLET
            new Element(APPLET, "APPLET", Element.CONTAINER | Element.HTML5_SPECIAL, BODY, null),
            // AREA - O EMPTY
            new Element(AREA, "AREA", Element.EMPTY | Element.HTML5_SPECIAL, BODY, null),

            new Element(ARTICLE, "ARTICLE", Element.BLOCK | Element.HTML5_SPECIAL, BODY, new short[] {P}),

            new Element(ASIDE, "ASIDE", Element.BLOCK | Element.HTML5_SPECIAL, BODY, new short[] {P}),

            new Element(AUDIO, "AUDIO", Element.CONTAINER, BODY, null),
        };
        elementsArray['B' - 'A'] = new Element[] {
            // B - - (%inline;)*
            new Element(B, "B", Element.INLINE | Element.FORMATTING, BODY, new short[] {SVG}),
            // BASE - O EMPTY
            new Element(BASE, "BASE", Element.EMPTY | Element.HTML5_SPECIAL, HEAD, null),
            // BASEFONT
            new Element(BASEFONT, "BASEFONT", Element.EMPTY | Element.HTML5_SPECIAL, HEAD, null),

            new Element(BDI, "BDI", Element.INLINE, BODY, null),
            // BDO - - (%inline;)*
            new Element(BDO, "BDO", Element.INLINE, BODY, null),
            // BGSOUND
            new Element(BGSOUND, "BGSOUND", Element.EMPTY | Element.HTML5_SPECIAL, HEAD, null),
            // BIG - - (%inline;)*
            new Element(BIG, "BIG", Element.INLINE | Element.FORMATTING, BODY, new short[]{SVG}),
            // BLOCKQUOTE - - (%block;|SCRIPT)+
            new Element(BLOCKQUOTE, "BLOCKQUOTE", Element.BLOCK | Element.HTML5_SPECIAL, BODY, new short[]{P, SVG}),
            // BODY O O (%block;|SCRIPT)+ +(INS|DEL)
            new Element(BODY, "BODY", Element.CONTAINER | Element.HTML5_SPECIAL, HTML, new short[]{HEAD, SVG}),
            // BR - O EMPTY
            new Element(BR, "BR", Element.EMPTY | Element.HTML5_SPECIAL, BODY, new short[]{SVG}),
            // BUTTON - - (%flow;)* -(A|%formctrl;|FORM|FIELDSET)
            new Element(BUTTON, "BUTTON", Element.INLINE | Element.BLOCK | Element.HTML5_SPECIAL, BODY, new short[]{BUTTON}),
        };
        elementsArray['C' - 'A'] = new Element[] {
            new Element(CANVAS, "CANVAS",  Element.CONTAINER, BODY, null),
            // CAPTION - - (%inline;)*
            new Element(CAPTION, "CAPTION", Element.INLINE | Element.HTML5_SPECIAL, TABLE, null),
            // CENTER,
            new Element(CENTER, "CENTER", Element.CONTAINER | Element.HTML5_SPECIAL, BODY, new short[] {P, SVG}),
            // CITE - - (%inline;)*
            new Element(CITE, "CITE", Element.INLINE, BODY, null),
            // CODE - - (%inline;)*
            new Element(CODE, "CODE", Element.INLINE | Element.FORMATTING, BODY, new short[]{SVG}),
            // COL - O EMPTY
            new Element(COL, "COL", Element.EMPTY | Element.HTML5_SPECIAL, COLGROUP, null),
            // COLGROUP - O (COL)*
            new Element(COLGROUP, "COLGROUP", Element.CONTAINER | Element.HTML5_SPECIAL, TABLE, new short[]{COL, COLGROUP}),
        };
        elementsArray['D' - 'A'] = new Element[] {
            new Element(DATA, "DATA",  Element.CONTAINER, BODY, null),

            new Element(DATALIST, "DATALIST",  Element.CONTAINER, BODY, null),

            // DEL - - (%flow;)*
            new Element(DEL, "DEL", Element.INLINE, BODY, null),

            new Element(DETAILS, "DETAILS", Element.BLOCK | Element.HTML5_SPECIAL, BODY, new short[] {P}),
            // DFN - - (%inline;)*
            new Element(DFN, "DFN", Element.INLINE, BODY, null),

            new Element(DIALOG, "DIALOG",  Element.CONTAINER, BODY, new short[] {P}),
            // DIR
            new Element(DIR, "DIR", Element.CONTAINER | Element.HTML5_SPECIAL, BODY, new short[] {P}),
            // DIV - - (%flow;)*
            new Element(DIV, "DIV", Element.CONTAINER | Element.HTML5_SPECIAL, BODY, new short[]{P, SVG}),
            // DD - O (%flow;)*
            new Element(DD, "DD", Element.BLOCK | Element.HTML5_SPECIAL, BODY, new short[]{DT, DD, P, SVG}),
            // DL - - (DT|DD)+
            new Element(DL, "DL", Element.BLOCK | Element.CONTAINER | Element.HTML5_SPECIAL, BODY, new short[] {P, SVG}),
            // DT - O (%inline;)*
            new Element(DT, "DT", Element.BLOCK | Element.HTML5_SPECIAL, BODY, new short[]{DT, DD, P, SVG}),
        };
        elementsArray['E' - 'A'] = new Element[] {
            // EM - - (%inline;)*
            new Element(EM, "EM", Element.INLINE | Element.FORMATTING, BODY, new short[]{SVG}),
            // EMBED
            new Element(EMBED, "EMBED", Element.EMPTY | Element.HTML5_SPECIAL, BODY, new short[]{SVG}),
        };
        elementsArray['F' - 'A'] = new Element[] {
            // FIELDSET - - (#PCDATA,LEGEND,(%flow;)*)
            new Element(FIELDSET, "FIELDSET", Element.CONTAINER | Element.HTML5_SPECIAL, BODY, new short[] {P}),

            new Element(FIGCAPTION, "FIGCAPTION", Element.BLOCK | Element.HTML5_SPECIAL, BODY, new short[] {P}),

            new Element(FIGURE, "FIGURE", Element.BLOCK | Element.HTML5_SPECIAL, BODY, new short[] {P}),
            // FONT
            new Element(FONT, "FONT", Element.CONTAINER | Element.FORMATTING, BODY, null),

            new Element(FOOTER, "FOOTER", Element.BLOCK | Element.HTML5_SPECIAL, BODY, new short[] {P}),

            // FORM - - (%block;|SCRIPT)+ -(FORM)
            new Element(FORM, "FORM", Element.CONTAINER | Element.HTML5_SPECIAL, new short[]{BODY, TD, DIV}, new short[]{P}),
            // FRAME - O EMPTY
            new Element(FRAME, "FRAME", Element.EMPTY | Element.HTML5_SPECIAL, FRAMESET, null),
            // FRAMESET - - ((FRAMESET|FRAME)+ & NOFRAMES?)
            new Element(FRAMESET, "FRAMESET", Element.CONTAINER | Element.HTML5_SPECIAL, HTML, new short[]{HEAD}),
        };
        elementsArray['H' - 'A'] = new Element[] {
            // (H1|H2|H3|H4|H5|H6) - - (%inline;)*
            new Element(H1, "H1", Element.BLOCK | Element.HTML5_SPECIAL, new short[]{BODY, A}, new short[]{H1, H2, H3, H4, H5, H6, P, SVG}),
            new Element(H2, "H2", Element.BLOCK | Element.HTML5_SPECIAL, new short[]{BODY, A}, new short[]{H1, H2, H3, H4, H5, H6, P, SVG}),
            new Element(H3, "H3", Element.BLOCK | Element.HTML5_SPECIAL, new short[]{BODY, A}, new short[]{H1, H2, H3, H4, H5, H6, P, SVG}),
            new Element(H4, "H4", Element.BLOCK | Element.HTML5_SPECIAL, new short[]{BODY, A}, new short[]{H1, H2, H3, H4, H5, H6, P, SVG}),
            new Element(H5, "H5", Element.BLOCK | Element.HTML5_SPECIAL, new short[]{BODY, A}, new short[]{H1, H2, H3, H4, H5, H6, P, SVG}),
            new Element(H6, "H6", Element.BLOCK | Element.HTML5_SPECIAL, new short[]{BODY, A}, new short[]{H1, H2, H3, H4, H5, H6, P, SVG}),
            // HEAD O O (%head.content;) +(%head.misc;)
            new Element(HEAD, "HEAD", Element.HTML5_SPECIAL, HTML, null),

            new Element(HEADER, "HEADER", Element.BLOCK | Element.HTML5_SPECIAL, BODY, new short[] {P}),

            new Element(HGROUP, "HGROUP", Element.BLOCK | Element.HTML5_SPECIAL, BODY, new short[] {P}),

            // HR - O EMPTY
            new Element(HR, "HR", Element.EMPTY | Element.HTML5_SPECIAL, new short[]{BODY, SELECT}, new short[]{P, SVG}),
            // HTML O O (%html.content;)
            new Element(HTML, "HTML", Element.HTML5_SPECIAL, null, null),
        };
        elementsArray['I' - 'A'] = new Element[] {
            // I - - (%inline;)*
            new Element(I, "I", Element.INLINE | Element.FORMATTING, BODY, new short[]{SVG}),
            // IFRAME
            new Element(IFRAME, "IFRAME", Element.BLOCK | Element.HTML5_SPECIAL, BODY, null),
            // IMG - O EMPTY
            new Element(IMG, "IMG", Element.EMPTY | Element.HTML5_SPECIAL, BODY, new short[]{SVG}),

            new Element(IMAGE, "IMAGE", Element.EMPTY, BODY, null),
            // INPUT - O EMPTY
            new Element(INPUT, "INPUT", Element.EMPTY | Element.HTML5_SPECIAL, BODY, new short[]{SELECT}),
            // INS - - (%flow;)*
            new Element(INS, "INS", Element.INLINE, BODY, null),
        };
        elementsArray['K' - 'A'] = new Element[] {
            // KBD - - (%inline;)*
            new Element(KBD, "KBD", Element.INLINE, BODY, null),
            // KEYGEN
            new Element(KEYGEN, "KEYGEN", Element.EMPTY | Element.HTML5_SPECIAL, BODY, null),
        };
        elementsArray['L' - 'A'] = new Element[] {
            // LABEL - - (%inline;)* -(LABEL)
            new Element(LABEL, "LABEL", Element.INLINE, BODY, null),
            // LEGEND - - (%inline;)*
            new Element(LEGEND, "LEGEND", Element.INLINE, BODY, null),
            // LI - O (%flow;)*
            new Element(LI, "LI", Element.CONTAINER | Element.HTML5_SPECIAL, new short[]{BODY, UL, OL, MENU}, new short[]{LI, P, SVG}),
            // LINK - O EMPTY
            new Element(LINK, "LINK", Element.EMPTY | Element.HTML5_SPECIAL, HEAD, null),
            // LISTING
            new Element(LISTING, "LISTING", Element.BLOCK | Element.HTML5_SPECIAL, BODY, new short[] {P, SVG}),
        };
        elementsArray['M' - 'A'] = new Element[] {
            new Element(MAIN, "MAIN", Element.BLOCK | Element.HTML5_SPECIAL, BODY, new short[] {P}),
            // MAP - - ((%block;) | AREA)+
            new Element(MAP, "MAP", Element.INLINE, BODY, null),

            new Element(MARK, "MARK",  Element.CONTAINER, BODY, null),
            // MARQUEE
            new Element(MARQUEE, "MARQUEE", Element.CONTAINER | Element.HTML5_SPECIAL, BODY, null),
            // MENU
            new Element(MENU, "MENU", Element.CONTAINER | Element.HTML5_SPECIAL, BODY, new short[] {P, SVG}),
            // METER
            new Element(METER, "METER",  Element.CONTAINER, BODY, null),
            // META - O EMPTY
            new Element(META, "META", Element.EMPTY | Element.HTML5_SPECIAL, HEAD, new short[]{STYLE, TITLE, SVG}),
        };
        elementsArray['N' - 'A'] = new Element[] {
            new Element(NAV, "NAV", Element.BLOCK | Element.HTML5_SPECIAL, BODY, new short[] {P}),
            // NOBR
            new Element(NOBR, "NOBR", Element.INLINE | Element.FORMATTING, BODY, new short[]{NOBR, SVG}),
            // NOEMBED
            new Element(NOEMBED, "NOEMBED", Element.CONTAINER | Element.HTML5_SPECIAL, BODY, null),
            // NOFRAMES - - (BODY) -(NOFRAMES)
            new Element(NOFRAMES, "NOFRAMES", Element.CONTAINER | Element.HTML5_SPECIAL, new short[]{HEAD, BODY, FRAMESET}, null),
            // NOSCRIPT - - (%block;)+
            new Element(NOSCRIPT, "NOSCRIPT", Element.CONTAINER | Element.HTML5_SPECIAL, new short[]{HEAD, BODY}, null),
        };
        elementsArray['O' - 'A'] = new Element[] {
            // OBJECT - - (PARAM | %flow;)*
            new Element(OBJECT, "OBJECT", Element.CONTAINER | Element.HTML5_SPECIAL, BODY, null),
            // OL - - (LI)+
            new Element(OL, "OL", Element.BLOCK | Element.HTML5_SPECIAL, BODY, new short[] {P, SVG}),
            // OPTGROUP - - (OPTION)+
            // no closes list: what an optgroup start tag closes depends on whether a select is in
            // scope (then the implied end tags, e.g. an open option or optgroup; otherwise only an
            // option that is the current node); see HTMLTagBalancer.closeForOptionOrOptgroup()
            new Element(OPTGROUP, "OPTGROUP", Element.INLINE, BODY, null),
            // OPTION - O (#PCDATA)
            // no closes list: what an option start tag closes depends on whether a select is in
            // scope (then the implied end tags except optgroup, e.g. an open option or p; otherwise
            // only an option that is the current node); see HTMLTagBalancer.closeForOptionOrOptgroup()
            new Element(OPTION, "OPTION", Element.INLINE, BODY, null),

            new Element(OUTPUT, "OUTPUT",  Element.CONTAINER, BODY, null),
        };
        elementsArray['P' - 'A'] = new Element[] {
            // P - O (%inline;)*
            new Element(P, "P", Element.CONTAINER | Element.HTML5_SPECIAL, BODY, new short[]{P, SVG}),
            // PARAM - O EMPTY
            new Element(PARAM, "PARAM", Element.EMPTY | Element.HTML5_SPECIAL, BODY, null),

            new Element(PICTURE, "PICTURE",  Element.CONTAINER, BODY, null),
            // PLAINTEXT
            new Element(PLAINTEXT, "PLAINTEXT", Element.SPECIAL | Element.HTML5_SPECIAL, BODY, new short[]{P}),
            // PRE - - (%inline;)* -(%pre.exclusion;)
            new Element(PRE, "PRE", Element.BLOCK | Element.HTML5_SPECIAL, BODY, new short[] {P, SVG}),

            new Element(PROGRESS, "PROGRESS",  Element.CONTAINER, BODY, null),
        };
        elementsArray['Q' - 'A'] = new Element[] {
            // Q - - (%inline;)*
            new Element(Q, "Q", Element.INLINE, BODY, null),
        };
        elementsArray['R' - 'A'] = new Element[] {
            // RB
            new Element(RB, "RB", Element.INLINE, BODY, null),
            // RBC
            new Element(RBC, "RBC", 0, BODY, null),
            // RP
            new Element(RP, "RP", Element.INLINE, BODY, null),
            // RT
            new Element(RT, "RT", Element.INLINE, BODY, null),
            // RTC
            new Element(RTC, "RTC", Element.INLINE, BODY, null),
            // RUBY
            new Element(RUBY, "RUBY", Element.CONTAINER, BODY, new short[]{SVG}),
        };
        elementsArray['S' - 'A'] = new Element[] {
            // S
            new Element(S, "S", Element.INLINE | Element.FORMATTING, BODY, new short[]{SVG}),
            // SAMP - - (%inline;)*
            new Element(SAMP, "SAMP", Element.INLINE, BODY, null),
            // SCRIPT - - %Script;
            new Element(SCRIPT, "SCRIPT", Element.SPECIAL | Element.SCRIPT_SUPPORTING | Element.HTML5_SPECIAL,
                            new short[]{HEAD, BODY}, null),

            new Element(SEARCH, "SEARCH", Element.BLOCK | Element.HTML5_SPECIAL, BODY, new short[]{P}),
            new Element(SECTION, "SECTION", Element.BLOCK | Element.HTML5_SPECIAL, BODY, new short[]{P}),
            // SELECT - - (OPTGROUP|OPTION)+
            new Element(SELECT, "SELECT", Element.CONTAINER | Element.HTML5_SPECIAL, BODY, new short[]{SELECT}),

            new Element(SLOT, "SLOT",  Element.CONTAINER, BODY, null),
            // SMALL - - (%inline;)*
            new Element(SMALL, "SMALL", Element.INLINE | Element.FORMATTING, BODY, new short[]{SVG}),
            // SOURCE
            new Element(SOURCE, "SOURCE", Element.EMPTY | Element.HTML5_SPECIAL, BODY, null),
            // SPAN - - (%inline;)*
            new Element(SPAN, "SPAN", Element.CONTAINER, BODY, new short[]{SVG}),
            // STRIKE
            new Element(STRIKE, "STRIKE", Element.INLINE | Element.FORMATTING, BODY, new short[]{SVG}),
            // STRONG - - (%inline;)*
            new Element(STRONG, "STRONG", Element.INLINE | Element.FORMATTING, BODY, new short[]{SVG}),
            // STYLE - - %StyleSheet;
            new Element(STYLE, "STYLE", Element.SPECIAL | Element.HTML5_SPECIAL, new short[]{HEAD, BODY}, new short[]{STYLE, TITLE, META}),
            // SUB - - (%inline;)*
            new Element(SUB, "SUB", Element.INLINE, BODY, new short[]{SVG}),

            new Element(SUMMARY, "SUMMARY", Element.BLOCK | Element.HTML5_SPECIAL, BODY, new short[] {P}),
            // SUP - - (%inline;)*
            new Element(SUP, "SUP", Element.INLINE, BODY, new short[]{SVG}),

            // SVG - - (%SVG;)*
            new Element(SVG, "SVG", Element.CONTAINER, BODY, null),
        };
        elementsArray['T' - 'A'] = new Element[] {
            // TABLE - - (CAPTION?, (COL*|COLGROUP*), THEAD?, TFOOT?, TBODY+)
            new Element(TABLE, "TABLE", Element.BLOCK | Element.CONTAINER | Element.HTML5_SPECIAL, BODY, new short[]{SVG}),
            // TBODY O O (TR)+
            new Element(TBODY, "TBODY", Element.HTML5_SPECIAL, TABLE, new short[]{FORM, THEAD, TBODY, TFOOT, TD, TH, TR, COLGROUP}),
            // TD - O (%flow;)*
            new Element(TD, "TD", Element.CONTAINER | Element.HTML5_SPECIAL, TR, TABLE, new short[]{TD, TH}),

            new Element(TEMPLATE, "TEMPLATE", Element.CONTAINER | Element.SCRIPT_SUPPORTING | Element.HTML5_SPECIAL,
                            new short[]{HEAD, BODY}, null),
            // TEXTAREA - - (#PCDATA)
            new Element(TEXTAREA, "TEXTAREA", Element.SPECIAL | Element.HTML5_SPECIAL, BODY, null),
            // TFOOT - O (TR)+
            new Element(TFOOT, "TFOOT", Element.HTML5_SPECIAL, TABLE, new short[]{THEAD, TBODY, TFOOT, TD, TH, TR}),
            // TH - O (%flow;)*
            new Element(TH, "TH", Element.CONTAINER | Element.HTML5_SPECIAL, TR, TABLE, new short[]{TD, TH}),
            // THEAD - O (TR)+
            new Element(THEAD, "THEAD", Element.HTML5_SPECIAL, TABLE, new short[]{THEAD, TBODY, TFOOT, TD, TH, TR, COLGROUP}),

            new Element(TIME, "TIME",  Element.CONTAINER, BODY, null),
            // TITLE - - (#PCDATA) -(%head.misc;)
            new Element(TITLE, "TITLE", Element.SPECIAL | Element.HTML5_SPECIAL, new short[]{HEAD, BODY}, null),
            // TR - O (TH|TD)+
            new Element(TR, "TR", Element.BLOCK | Element.HTML5_SPECIAL, new short[]{TBODY, THEAD, TFOOT}, TABLE,
                    new short[]{FORM, TD, TH, TR, COLGROUP, DIV}),

            new Element(TRACK, "TRACK", Element.EMPTY | Element.HTML5_SPECIAL, BODY, null),
            // TT - - (%inline;)*
            new Element(TT, "TT", Element.INLINE | Element.FORMATTING, BODY, new short[]{SVG}),
        };
        elementsArray['U' - 'A'] = new Element[] {
            // U,
            new Element(U, "U", Element.INLINE | Element.FORMATTING, BODY, new short[]{SVG}),
            // UL - - (LI)+
            new Element(UL, "UL", Element.CONTAINER | Element.HTML5_SPECIAL, BODY, new short[] {P, SVG}),
        };
        elementsArray['V' - 'A'] = new Element[] {
            // VAR - - (%inline;)*
            new Element(VAR, "VAR", Element.INLINE, BODY, new short[]{SVG}),

            new Element(VIDEO, "VIDEO", Element.CONTAINER, BODY, null),
        };
        elementsArray['W' - 'A'] = new Element[] {
            // WBR
            new Element(WBR, "WBR", Element.EMPTY | Element.HTML5_SPECIAL, BODY, null),
        };
        elementsArray['X' - 'A'] = new Element[] {
            // XMP
            new Element(XMP, "XMP", Element.SPECIAL | Element.HTML5_SPECIAL, BODY, new short[] {P}),
        };

        // keep contiguous list of elements for lookups by code
        final HashMap<String, Element> defaultByNameRef = new HashMap<>(256);
        int maxCode = 0;
        for (final Element[] elements : elementsArray) {
            if (elements != null) {
                for (final Element element : elements) {
                    defaultByNameRef.put(element.name, element);
                    if (element.code > maxCode) {
                        maxCode = element.code;
                    }
                }
            }
        }

        final int tableLen = Math.max(maxCode, DEFAULT_NO_SUCH_ELEMENT.code) + 1;
        DEFAULT_ELEMENTS_BY_CODE = new Element[tableLen];
        for (final Element element : defaultByNameRef.values()) {
            DEFAULT_ELEMENTS_BY_CODE[element.code] = element;
        }

        DEFAULT_ELEMENTS_BY_NAME = new FastHashMap<>(2 * maxCode, 0.50f);
        for (int i = 0; i < tableLen; i++) {
            final Element element = DEFAULT_ELEMENTS_BY_CODE[i];
            if (element != null) {
                defineParents(element, DEFAULT_ELEMENTS_BY_CODE);
                DEFAULT_ELEMENTS_BY_NAME.put(element.name, element);
                DEFAULT_ELEMENTS_BY_NAME.put(element.lowercaseName, element);
            }
        }

        defineParents(DEFAULT_NO_SUCH_ELEMENT, DEFAULT_ELEMENTS_BY_CODE);
        DEFAULT_ELEMENTS_BY_CODE[DEFAULT_NO_SUCH_ELEMENT.code] = DEFAULT_NO_SUCH_ELEMENT;
    }

    /**
     * Creates the element information for all elements known to the parser.
     */
    public HTMLElements() {
        NO_SUCH_ELEMENT = DEFAULT_NO_SUCH_ELEMENT;
        elementsByName_ = DEFAULT_ELEMENTS_BY_NAME;
    }

    /**
     * Adds or replaces an element definition in the collection.
     * Rebuilds the internal lookup structures to reflect the change.
     *
     * @param element the element to add or replace
     */
    public void setElement(final Element element) {
        synchronized (this) {
            if (elementsByNameForReference_ == null) {
                elementsByNameForReference_ = new HashMap<>(256);
                for (final Element e : DEFAULT_ELEMENTS_BY_CODE) {
                    if (e != null && e != DEFAULT_NO_SUCH_ELEMENT) {
                        elementsByNameForReference_.put(e.name, new Element(e));
                    }
                }
                noSuchElement_ = new Element(DEFAULT_NO_SUCH_ELEMENT);
            }
            if (element.code == UNKNOWN && element.name.isEmpty()) {
                noSuchElement_ = element;
            }
            else {
                elementsByNameForReference_.put(element.name, element);
            }

            // rebuild the information "trees"
            setupOptimizedVersions();
        }
    }

    private void setupOptimizedVersions() {
        // get us the max length
        int maxCode = 0;
        for (final Element e : elementsByNameForReference_.values()) {
            if (e.code > maxCode) {
                maxCode = e.code;
            }
        }

        // we got x amount of elements + 1 unknown
        // put that into an array instead of a map, that
        // is a faster look up and avoids equals
        // ATTENTION: Due to some HtmlUnit custom tag handling that overwrites our
        // list here, we might get a list with holes, so check the range first
        final Element noSuch = noSuchElement_;
        final Element[] elementsByCode = new Element[Math.max(maxCode, noSuch.code) + 1];
        for (final Element v : elementsByNameForReference_.values()) {
            elementsByCode[v.code] = v;
        }

        // add all together and also get us a second version that is
        // lowercase only for faster lower case lookups, hence we have twice
        // the size of the map as we need to store both versions
        final FastHashMap<String, Element> byName = new FastHashMap<>(2 * Math.max(1, maxCode), 0.50f);

        for (int i = 0; i < elementsByCode.length; i++) {
            final Element element = elementsByCode[i];
            if (element != null) {
                // initialize cross references to parent elements
                defineParents(element, elementsByCode);

                byName.put(element.name, element);
                byName.put(element.lowercaseName, element);
            }
        }

        defineParents(noSuch, elementsByCode);
        elementsByCode[noSuch.code] = noSuch;

        // publish fully populated map via volatile write
        elementsByName_ = byName;
    }

    private static void defineParents(final Element element, final Element[] elementsByCode) {
        final short[] codes = element.parentCodes_;
        if (codes != null) {
            final Element[] parents = new Element[codes.length];
            for (int j = 0; j < codes.length; j++) {
                final short code = codes[j];
                parents[j] = (code >= 0 && code < elementsByCode.length) ? elementsByCode[code] : null;
            }
            element.parent = parents;
        }
    }

    private static boolean needsLowerCase(final String s) {
        final int len = s.length();
        for (int i = 0; i < len; i++) {
            final char c = s.charAt(i);
            if ((c >= 'A' && c <= 'Z') || c >= 0x80) {
                return true;
            }
        }
        return false;
    }

    final Element createUnknownElement(final String ename) {
        final Element noSuch = noSuchElement_;
        final Element element = new Element(UNKNOWN,
                                            ename.toUpperCase(Locale.ROOT),
                                            noSuch.flags,
                                            noSuch.parentCodes_,
                                            noSuch.bounds,
                                            noSuch.closes);
        element.parent = noSuch.parent;
        return element;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final Element getElement(final String ename) {
        final Element element = getElement(ename, NO_SUCH_ELEMENT);
        if (element == NO_SUCH_ELEMENT) {
            return createUnknownElement(ename);
        }
        return element;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final Element getElement(final String ename, final Element elementIfNotFound) {
        final FastHashMap<String, Element> byName = elementsByName_;
        // check the current form casing first, which is mostly lowercase only
        Element r = byName.get(ename);
        if (r == null) {
            if (!needsLowerCase(ename)) {
                return elementIfNotFound;
            }
            // we have not found it in its current form, might be mixed case,
            // so try all lowercase for sanity, we speculated that
            // good HTML is mostly all lowercase in the first place so this is the
            // fallback for atypical HTML
            r = byName.get(ename.toLowerCase(Locale.ROOT));
        }
        if (r == null) {
            return elementIfNotFound;
        }

        return r;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final Element getElementLC(final String enameLC, final Element elementIfNotFound) {
        final Element r = elementsByName_.get(enameLC);
        return r == null ? elementIfNotFound : r;
    }

    /**
     * An implementation of {@link HTMLElementsProvider} that wraps an {@link HTMLElements}
     * instance and adds a simple cache for unknown element lookups.
     * <p>
     * This class is optimized for repeated element name lookups, especially for names
     * that are not present in the known elements set. It avoids repeated lowercasing
     * and unnecessary lookups for unknown elements by caching misses.</p>
     *
     * <p>
     * This implementation is not thread-safe.</p>
     *
     */
    public static class HTMLElementsWithCache implements HTMLElementsProvider {

        private static final int MAX_UNKNOWN_CACHE_SIZE = 512;

        private final HTMLElements htmlElements_;

        // this map helps us to know what elements we don't have and speed things up
        private final FastHashMap<String, Boolean> unknownElements_;

        /**
         * Creates a provider that caches the lookups of unknown element names.
         *
         * @param htmlElements the element information to delegate to
         */
        public HTMLElementsWithCache(final HTMLElements htmlElements) {
            htmlElements_ = htmlElements;
            unknownElements_ = new FastHashMap<>(11, 0.50f);
        }

        final Element createUnknownElement(final String ename) {
            return htmlElements_.createUnknownElement(ename);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Element getElement(final String ename) {
            final Element element = getElement(ename, htmlElements_.NO_SUCH_ELEMENT);
            if (element == htmlElements_.NO_SUCH_ELEMENT) {
                return htmlElements_.createUnknownElement(ename);
            }
            return element;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Element getElement(final String ename, final Element elementIfNotFound) {
            final FastHashMap<String, Element> byName = htmlElements_.elementsByName_;
            Element r = byName.get(ename);
            if (r == null) {
                if (!needsLowerCase(ename)) {
                    return elementIfNotFound;
                }
                // check first if we know that we don't know and avoid the
                // lower casing later
                if (unknownElements_.get(ename) != null) {
                    // we added it to the cache, so we know it has been
                    // queried once unsuccessfully before
                    return elementIfNotFound;
                }

                // we have not found it in its current form, might be mixed case,
                // so try all lowercase for sanity, we speculated that
                // good HTML is mostly all lowercase in the first place so this is the
                // fallback for atypical HTML
                // we also have not seen that element missing yet
                r = byName.get(ename.toLowerCase(Locale.ROOT));
                if (r == null) {
                    // remember that we had a miss (bounded to avoid unbounded growth)
                    if (unknownElements_.size() < MAX_UNKNOWN_CACHE_SIZE) {
                        unknownElements_.put(ename, Boolean.TRUE);
                    }
                    return elementIfNotFound;
                }
            }

            return r;
        }

        @Override
        public Element getElementLC(final String enameLC, final Element elementIfNotFound) {
            return htmlElements_.getElementLC(enameLC, elementIfNotFound);
        }
    }

    /**
     * Element information.
     */
    public static class Element {

        /** Inline element. */
        public static final int INLINE = 0x01;

        /** Block element. */
        public static final int BLOCK = 0x02;

        /** Empty element. */
        public static final int EMPTY = 0x04;

        /** Container element. */
        public static final int CONTAINER = 0x08;

        /** Special element. */
        public static final int SPECIAL = 0x10;

        /**
         * Script-supporting elements.
         * <a href='https://html.spec.whatwg.org/#script-supporting-elements'>Script-supporting elements</a>
         */
        public static final int SCRIPT_SUPPORTING = 0x20;

        /**
         * Formatting elements.
         * <a href='https://html.spec.whatwg.org/#formatting'>active formatting elements</a>
         */
        public static final int FORMATTING = 0x40;

        /**
         * Element of the "special" category of the HTML5 parsing algorithm, see
         * <a href='https://html.spec.whatwg.org/#special'>special elements</a>.
         * Not to be confused with {@link #SPECIAL}, which marks elements with
         * special content handling (script, style, textarea, ...).
         */
        public static final int HTML5_SPECIAL = 0x80;

        /** The element code. */
        public final short code;

        /** The element name. */
        public final String name;

        /** The element name. */
        public final String lowercaseName;

        /** Informational flags. */
        public final int flags;

        /** Parent elements. */
        public Element[] parent;

        /** The bounding element code. */
        public final short bounds;

        /** List of elements this element can close. */
        public final short[] closes;

        /** Bitmask of element codes in {@link #closes} for codes 0..63, 64..127, 128..191. */
        private final long closesMask0_;
        private final long closesMask1_;
        private final long closesMask2_;
        private final boolean hasClosesOverflow_;

        /** Parent elements. */
        final short[] parentCodes_;

        Element(final Element src) {
            this.code = src.code;
            this.name = src.name;
            this.lowercaseName = src.lowercaseName;
            this.flags = src.flags;
            this.parentCodes_ = src.parentCodes_;
            this.parent = null;
            this.bounds = src.bounds;
            this.closes = src.closes;
            this.closesMask0_ = src.closesMask0_;
            this.closesMask1_ = src.closesMask1_;
            this.closesMask2_ = src.closesMask2_;
            this.hasClosesOverflow_ = src.hasClosesOverflow_;
        }

        /**
         * Constructs an element object.
         *
         * @param code The element code.
         * @param name The element name.
         * @param flags Informational flags
         * @param parent Natural closing parent name.
         * @param closes List of elements this element can close.
         */
        public Element(final short code, final String name, final int flags,
                final short parent, final short[] closes) {
            this(code, name, flags, new short[]{parent}, (short) -1, closes);
        }

        /**
         * Constructs an element object.
         *
         * @param code The element code.
         * @param name The element name.
         * @param flags Informational flags
         * @param parent Natural closing parent name.
         * @param bounds bounds
         * @param closes List of elements this element can close.
         */
        public Element(final short code, final String name, final int flags,
                final short parent, final short bounds, final short[] closes) {
            this(code, name, flags, new short[]{parent}, bounds, closes);
        }

        /**
         * Constructs an element object.
         *
         * @param code The element code.
         * @param name The element name.
         * @param flags Informational flags
         * @param parents Natural closing parent names.
         * @param closes List of elements this element can close.
         */
        public Element(final short code, final String name, final int flags,
                final short[] parents, final short[] closes) {
            this(code, name, flags, parents, (short) -1, closes);
        }

        /**
         * Constructs an element object.
         *
         * @param code The element code.
         * @param name The element name.
         * @param flags Informational flags
         * @param parents Natural closing parent names.
         * @param bounds bounds
         * @param closes List of elements this element can close.
         */
        public Element(final short code, final String name, final int flags,
                final short[] parents, final short bounds, final short[] closes) {
            this.code = code;
            this.name = name;
            this.lowercaseName = name.toLowerCase(Locale.ROOT);
            this.flags = flags;
            this.parentCodes_ = parents;
            this.parent = null;
            this.bounds = bounds;
            this.closes = closes;
            long m0 = 0;
            long m1 = 0;
            long m2 = 0;
            boolean overflow = false;
            if (closes != null) {
                for (final short c : closes) {
                    if (c >= 0 && c < 64) {
                        m0 |= 1L << c;
                    }
                    else if (c >= 64 && c < 128) {
                        m1 |= 1L << (c - 64);
                    }
                    else if (c >= 128 && c < 192) {
                        m2 |= 1L << (c - 128);
                    }
                    else {
                        overflow = true;
                    }
                }
            }
            this.closesMask0_ = m0;
            this.closesMask1_ = m1;
            this.closesMask2_ = m2;
            this.hasClosesOverflow_ = overflow;
        }

        /**
         * Returns true if this element is an inline element.
         *
         * @return true if this element is an inline element.
         */
        public final boolean isInline() {
            return (flags & INLINE) != 0;
        }

        /**
         * Returns true if this element is a block element.
         *
         * @return true if this element is a block element.
         */
        public final boolean isBlock() {
            return (flags & BLOCK) != 0;
        }

        /**
         * Returns true if this element is an empty element.
         *
         * @return true if this element is an empty element.
         */
        public final boolean isEmpty() {
            return (flags & EMPTY) != 0;
        }

        /**
         * Returns true if this element is a container element.
         *
         * @return true if this element is a container element.
         */
        public final boolean isContainer() {
            return (flags & CONTAINER) != 0;
        }

        /**
         * Returns true if this element is special -- if its content should be parsed ignoring markup.
         *
         * @return true if this element is special -- if its content
         *     should be parsed ignoring markup.
         */
        public final boolean isSpecial() {
            return (flags & SPECIAL) != 0;
        }

        /**
         * Returns true if this element is a script-supporting element.
         *
         * @return true if this element is a script-supporting element.
         */
        public final boolean isScriptSupporting() {
            return (flags & SCRIPT_SUPPORTING) != 0;
        }

        /**
         * Returns true if this element is a formatting element.
         *
         * @return true if this element is a formatting element.
         */
        public final boolean isFormatting() {
            return (flags & FORMATTING) != 0;
        }

        /**
         * Returns true if this element belongs to the "special" category of the HTML5 parsing algorithm.
         *
         * @return true if this element belongs to the "special" category of the HTML5 parsing algorithm
         */
        public boolean isHtml5Special() {
            return (flags & HTML5_SPECIAL) != 0;
        }

        /**
         * Returns true if this element can close the specified Element.
         *
         * @return true if this element can close the specified Element.
         *
         * @param tag The element.
         */
        public boolean closes(final short tag) {
            if (closes == null || tag < 0) {
                return false;
            }
            if (tag < 64) {
                return (closesMask0_ & (1L << tag)) != 0;
            }
            if (tag < 128) {
                return (closesMask1_ & (1L << (tag - 64))) != 0;
            }
            if (tag < 192) {
                return (closesMask2_ & (1L << (tag - 128))) != 0;
            }
            if (hasClosesOverflow_) {
                for (final short close : closes) {
                    if (close == tag) {
                        return true;
                    }
                }
            }
            return false;
        }

        /**
         * Returns a hash code for this object.
         *
         * @return a hash code for this object.
         */
        @Override
        public int hashCode() {
            return lowercaseName.hashCode();
        }

        /**
         * Returns true if the objects are equal.
         *
         * @return true if the objects are equal.
         */
        @Override
        public boolean equals(final Object o) {
            if (o instanceof Element e) {
                return lowercaseName.equals(e.lowercaseName);
            }
            return false;
        }

        /**
         * Returns a simple representation to make debugging easier.
         *
         * @return a simple representation to make debugging easier
         */
        @Override
        public String toString() {
            return super.toString() + "(name=" + name + ")";
        }

        /**
         * Indicates if the provided element is an accepted parent of current element.
         * @param element the element to test for "paternity"
         * @return <code>true</code> if <code>element</code> belongs to the {@link #parent}
         */
        public boolean isParent(final Element element) {
            final Element[] p = parent;
            if (p == null) {
                return false;
            }
            final int len = p.length;
            final short c = element.code;
            if (len == 1) {
                final Element p0 = p[0];
                return p0 != null && c == p0.code;
            }
            for (int i = 0; i < len; i++) {
                final Element pi = p[i];
                if (pi != null && c == pi.code) {
                    return true;
                }
            }
            return false;
        }
    }
}
