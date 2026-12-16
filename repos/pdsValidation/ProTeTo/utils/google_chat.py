import json
import requests
from queue import Queue
from threading import Thread, Lock
from time import sleep, time
from typing import List, Dict, Union, Optional
from datetime import datetime
from pytz import timezone

from utils.logger import Log
from utils.proteto_exception import ProtetoException

class GoogleChat:
    def __init__(self, webhook_url: str, max_retries: int = 3, retry_delay: int = 2):
        """
        Initialize GoogleChat with webhook URL and retry settings
        
        Args:
            webhook_url (str): The webhook URL for Google Chat
            max_retries (int): Maximum number of retry attempts for failed requests
            retry_delay (int): Delay between retries in seconds
        """
        self.webhook_url = webhook_url
        self.max_retries = max_retries
        self.retry_delay = retry_delay
        self.message_queue = Queue()
        self.rate_limit_lock = Lock()
        self.last_request_time = 0
        self.min_request_interval = 1  # Minimum seconds between requests
        
        # Start worker thread for processing queued messages
        self.worker = Thread(target=self._process_queue, daemon=True)
        self.worker.start()

    def _process_queue(self):
        """Process messages in the queue with rate limiting"""
        while True:
            message = self.message_queue.get()
            with self.rate_limit_lock:
                current_time = time()
                time_since_last = current_time - self.last_request_time
                if time_since_last < self.min_request_interval:
                    sleep(self.min_request_interval - time_since_last)
                try:
                    self._send_message(message)
                    self.last_request_time = time()
                except Exception as e:
                    Log.error(f"Failed to send queued message: {str(e)}")
            sleep(0.1)  # Prevent tight loop

    def _send_message(self, message: Dict) -> Dict:
        """
        Send a message to Google Chat with retry logic
        
        Args:
            message (Dict): Message payload to send
            
        Returns:
            Dict: Response from Google Chat API
        """
        headers = {"Content-Type": "application/json"}
        
        for attempt in range(self.max_retries):
            try:
                Log.info(f"Sending message to Google Chat. Attempt {attempt + 1}/{self.max_retries}")
                Log.debug(f"Message payload: {json.dumps(message, indent=2)}")
                
                response = requests.post(self.webhook_url, json=message, headers=headers)
                Log.info(f"Response status code: {response.status_code}")
                Log.debug(f"Response content: {response.text}")
                
                response.raise_for_status()
                Log.info("Successfully posted message to Google Chat")
                return response.json()
                
            except requests.exceptions.RequestException as e:
                if response.status_code == 429:  # Too Many Requests
                    sleep_time = self.retry_delay * (attempt + 1)
                    Log.warning(f"Rate limit hit, waiting {sleep_time} seconds")
                    sleep(sleep_time)
                    continue
                if attempt == self.max_retries - 1:
                    raise ProtetoException(f"Google Chat message sending failed: {str(e)}")
                Log.warning(f"Attempt {attempt + 1} failed: {str(e)}")
                sleep(self.retry_delay)

    def send_message(self, cards: List[Dict]) -> Dict:
        """
        Queue a message for sending
        
        Args:
            cards (List[Dict]): List of card objects to send
            
        Returns:
            Dict: Response from Google Chat API
        """
        self._validate_cards(cards)
        message = {"cards": cards}
        self.message_queue.put(message)

    def send_cards_v2_payload(self, payload: Dict) -> None:
        """Queue a Cards V2 message payload as-is.

        The legacy send_message wraps a Cards V1 dict; this method takes
        the FULL Cards V2 payload (including cardsV2 + optional
        fallbackText + text) so callers like the PR1l renderer can use
        Cards V2 widgets (decoratedText, columns, collapsible sections,
        buttonList with openLink) which Cards V1 doesn't support.

        Parameters
        ----------
        payload : Dict
            Must contain a 'cardsV2' key holding a list of
            {cardId, card} dicts. Optionally 'fallbackText' for mobile
            push notifications and 'text' for a leading plain-text line.

        Bypasses _validate_cards (which is V1-only).
        """
        if not isinstance(payload, dict):
            raise ValueError("payload must be a dict")
        if "cardsV2" not in payload:
            raise ValueError("payload must contain a 'cardsV2' key")
        if not isinstance(payload["cardsV2"], list):
            raise ValueError("payload['cardsV2'] must be a list")
        for entry in payload["cardsV2"]:
            if not isinstance(entry, dict) or "card" not in entry:
                raise ValueError("each cardsV2 entry must be a dict with a 'card' key")
        self.message_queue.put(payload)

    def send_threaded_message(self, thread_key: str, cards: List[Dict]) -> Dict:
        """
        Send a message in a specific thread
        
        Args:
            thread_key (str): Thread identifier
            cards (List[Dict]): List of card objects to send
            
        Returns:
            Dict: Response from Google Chat API
        """
        self._validate_cards(cards)
        message = {
            "cards": cards,
            "thread": {"name": thread_key}
        }
        self.message_queue.put(message)

    def _validate_cards(self, cards: List[Dict]):
        """Validate card structure before sending"""
        if not isinstance(cards, list):
            raise ValueError("Cards must be a list")
        for card in cards:
            if not isinstance(card, dict):
                raise ValueError("Each card must be a dictionary")
            if 'header' not in card or 'sections' not in card:
                raise ValueError("Cards must contain 'header' and 'sections'")

    @staticmethod
    def create_card(title: str, sections: List[Dict]) -> Dict:
        """Create a card with header and sections"""
        return {
            "header": {"title": title},
            "sections": sections
        }

    @staticmethod
    def create_section(widgets: List[Dict]) -> Dict:
        """Create a section with widgets"""
        return {"widgets": widgets}

    @staticmethod
    def create_divider() -> Dict:
        """Create a divider widget"""
        return {"divider": {}}

    @staticmethod
    def create_key_value(key: str, value: str, icon: Optional[str] = None) -> Dict:
        """Create a key-value widget"""
        kv = {
            "keyValue": {
                "topLabel": key,
                "content": value
            }
        }
        if icon:
            kv["keyValue"]["icon"] = icon
        return kv

    @staticmethod
    def create_text_paragraph(text: str) -> Dict:
        """Create a text paragraph widget"""
        return {
            "textParagraph": {
                "text": text
            }
        }

    @staticmethod
    def create_button(text: str, url: str) -> Dict:
        """Create a button widget"""
        return {
            "buttons": [{
                "textButton": {
                    "text": text,
                    "onClick": {
                        "openLink": {
                            "url": url
                        }
                    }
                }
            }]
        }

    @staticmethod
    def create_clickable_text(text: str, url: str, color: str = "#1a73e8") -> str:
        """Create a clickable text link with custom color"""
        return f'<font color="{color}"><u><a href="{url}">{text}</a></u></font>'

    @staticmethod
    def create_code_block(code: str, language: Optional[str] = None) -> str:
        """Create a formatted code block"""
        if language:
            return f"```{language}\n{code}\n```"
        return f"```\n{code}\n```"

    def create_status_card(self, status: str, title: str, description: str) -> Dict:
        """
        Create a standardized status card
        
        Args:
            status (str): Status message (e.g., "SUCCESS", "FAILURE")
            title (str): Card title
            description (str): Detailed description
        """
        color = "#00C851" if status == "SUCCESS" else "#ff4444"
        return self.create_card(
            title,
            [self.create_section([
                self.create_text_paragraph(
                    f'<font color="{color}">{status}</font>: {description}'
                )
            ])]
        )

    def create_table(self, headers: List[str], rows: List[List[str]]) -> Dict:
        """
        Create a formatted table widget
        
        Args:
            headers (List[str]): List of column headers
            rows (List[List[str]]): List of rows, each containing list of cell values
        """
        return {
            "table": {
                "columns": [{"header": h} for h in headers],
                "rows": [{"cells": [{"text": cell} for cell in row]} for row in rows]
            }
        }

    def get_ist_time(self) -> str:
        """Get current time in IST format"""
        ist = timezone('Asia/Kolkata')
        return datetime.now(ist).strftime("%d-%b-%Y %I:%M:%S %p IST")