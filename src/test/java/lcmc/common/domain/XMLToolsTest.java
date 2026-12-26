package lcmc.common.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.w3c.dom.Document;
import org.w3c.dom.Node;

import lcmc.logger.LoggerFactory;

final class XMLToolsTest {
    private static final String XML = "  <root><item name=\"first\">one</item><other/><item name=\"second\">two</item><empty/></root>\n";

    private boolean originalShowAppError;

    @BeforeEach
    void setUp() {
        originalShowAppError = LoggerFactory.getShowAppError();
        LoggerFactory.setShowAppError(false);
    }

    @AfterEach
    void tearDown() {
        LoggerFactory.setShowAppError(originalShowAppError);
    }

    @Test
    void documentShouldBeParsedFromTrimmedXml() {
        final Document document = XMLTools.getXMLDocument(XML);

        assertThat(document).isNotNull();
        assertThat(document.getDocumentElement().getNodeName()).isEqualTo("root");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  \n ", "no resources defined!", " no resources defined!\n"})
    void noDocumentShouldBeReturnedForMissingContent(final String xml) {
        assertThat(XMLTools.getXMLDocument(xml)).isNull();
    }

    @Test
    void noDocumentShouldBeReturnedForMalformedXml() {
        assertThat(XMLTools.getXMLDocument("<root><unclosed></root>")).isNull();
    }

    @Test
    void firstChildWithTagShouldBeFound() {
        final Node root = rootNode();

        final Node item = XMLTools.getChildNode(root, "item");

        assertThat(XMLTools.getAttribute(item, "name")).isEqualTo("first");
        assertThat(XMLTools.getChildNode(root, "missing")).isNull();
    }

    @Test
    void childWithTagShouldBeFoundAtPosition() {
        final Node root = rootNode();

        assertThat(XMLTools.getAttribute(XMLTools.getChildNode(root, "item", 0), "name")).isEqualTo("first");
        assertThat(XMLTools.getAttribute(XMLTools.getChildNode(root, "item", 1), "name")).isEqualTo("second");
        assertThat(XMLTools.getChildNode(root, "item", 2)).isNull();
    }

    @Test
    void missingAttributeShouldBeNull() {
        assertThat(XMLTools.getAttribute(XMLTools.getChildNode(rootNode(), "item"), "id")).isNull();
    }

    @Test
    void textOfNodeShouldBeReturned() {
        final Node root = rootNode();

        assertThat(XMLTools.getText(XMLTools.getChildNode(root, "item", 1))).isEqualTo("two");
        assertThat(XMLTools.getText(XMLTools.getChildNode(root, "empty"))).isEmpty();
    }

    private static Node rootNode() {
        return XMLTools.getChildNode(XMLTools.getXMLDocument(XML), "root");
    }
}
