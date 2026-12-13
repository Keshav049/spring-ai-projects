import html.parser
import pathlib
import re
import unittest


ROOT = pathlib.Path(__file__).parent


class ElementIds(html.parser.HTMLParser):
    def __init__(self):
        super().__init__()
        self.values = []

    def handle_starttag(self, tag, attrs):
        self.values.extend(value for key, value in attrs if key == "id")


class FrontendContractTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.html = (ROOT / "index.html").read_text(encoding="utf-8")
        cls.script = (ROOT / "app.js").read_text(encoding="utf-8")
        cls.styles = (ROOT / "styles.css").read_text(encoding="utf-8")
        cls.types = (ROOT / "api-types.d.ts").read_text(encoding="utf-8")

    def test_dom_ids_are_unique_and_script_references_exist(self):
        parser = ElementIds()
        parser.feed(self.html)
        ids = set(parser.values)
        self.assertEqual(len(parser.values), len(ids), "HTML IDs must be unique")
        referenced = set(re.findall(r'byId\(["\']([^"\']+)["\']\)', self.script))
        self.assertFalse(referenced - ids, f"Missing elements: {sorted(referenced - ids)}")

    def test_public_language_options_and_locales_are_present(self):
        for language in ("en", "hi", "mr"):
            self.assertIn(f'<option value="{language}">', self.html)
            self.assertRegex(self.script, rf"(?<![A-Za-z]){language}: \{{")

    def test_backend_contracts_cover_chat_feedback_citations_and_admin(self):
        for endpoint in (
            "/api/v1/civicdesk/chat",
            "/api/v1/civicdesk/feedback",
            "/api/v1/admin/sources",
            "/versions/ingest",
            "/ingestion-attempts",
        ):
            self.assertIn(endpoint, self.script)
        for contract in (
            "CivicDeskChatRequest",
            "CivicDeskChatResponse",
            "CivicDeskCitation",
            "CivicDeskFeedbackRequest",
            "CivicDeskFeedbackResponse",
            "CreateSourceRequest",
            "CreateSourceVersionRequest",
            "ChangeSourceStatusRequest",
            "SourceResponse",
            "SourceVersionResponse",
            "SourceChunkResponse",
            "SourceIngestionResponse",
            "AdminIngestionAttemptResponse",
        ):
            self.assertIn(contract, self.types)

    def test_tokens_are_not_persisted_and_small_screen_layout_exists(self):
        self.assertNotIn("localStorage", self.script)
        self.assertIn('headers.set("Authorization"', self.script)
        self.assertRegex(self.styles, r"@media\s*\(max-width:\s*760px\)")
        self.assertRegex(self.styles, r"@media\s*\(max-width:\s*430px\)")


if __name__ == "__main__":
    unittest.main()
