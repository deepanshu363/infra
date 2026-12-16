__copyright__ = 'Copyright 2023, Trellix'
__author__ = 'deepanshu.aggarwal@trellix.com'

import requests
import json
from utils.logger import Log
from utils.proteto_exception import ProtetoException


class MSTeams:

    '''
    You can use heading ,texts,links,lists,tables,buttons as the params

    Sample payload structure-:
      heading = "Sample Heading"
      texts = ["This is the first sample text.", "This is the second sample text."]
      links = [{"text": "Link 1", "url": "https://www.link1.com"}]
      lists = [("Sample List 1", ["Item 1", "Item 2", "Item 3"])]
      tables = [("Table Heading", {"Key 1": "Value 1", "Key 2": "Value 2", "Key 3": "Value 3"})
      buttons = [{"text": "View detailed results in Splunk", "url": f"{SPLUNK_URL}"}]
    '''

    def __init__(self, webhook_url):
        self.webhook_url = webhook_url

    def send_message(self, **kwargs):

        message = self.create_message(**kwargs)
        response = requests.post(self.webhook_url, data=message, headers={
            "Content-Type": "application/json"})
        response.raise_for_status()
        Log.info(f"-- Successfully posted data to teams --")
        return 0

    def create_message(self, **kwargs):
        # Create a message card with the given context and theme color
        message = {"@type": "MessageCard", "@context": "http://schema.org/extensions",
                   "themeColor": "0078D7", "summary": "none", "title": ""}

        # Add the message heading, if provided
        if "heading" in kwargs:
            message["title"] = kwargs["heading"]

        if "tables" in kwargs:
            if "sections" not in message:
                message["sections"] = []

            for table_heading, table_data in kwargs["tables"]:
                table_facts = []
                if table_heading:
                    table_facts.append(
                        {"name": f"{table_heading} :-", "value": ""})
                for key, value in table_data.items():
                    table_facts.append({"name": f"{key}", "value": value})

                section = {"activityTitle": "", "activitySubtitle": "",
                           "activityImage": "", "facts": table_facts, "text": ""}
                message["sections"].append(section)    

        # Add the message text, if provided
        if "texts" in kwargs:
            if "sections" not in message:
                message["sections"] = []

            # Add two newline characters between each text index
            text = "\n\n".join(kwargs["texts"])
            section = {"activityTitle": "", "activitySubtitle": "",
                       "activityImage": "", "facts": [], "text": text}

            message["sections"].append(section)

      

        # Add the message lists, if provided
        if "lists" in kwargs:
            if "sections" not in message:
                message["sections"] = []

            for list_heading, list_items in kwargs["lists"]:
                factset_facts = [{"name": "", "value": f"**{list_heading}**"}]
                for list_item in list_items:
                    factset_facts.append(
                        {"name": "", "value": f"- {list_item}"})

                section = {"activityTitle": "", "activitySubtitle": "",
                           "activityImage": "", "facts": factset_facts, "text": ""}
                message["sections"].append(section)

        # Add the message links, if provided
        if "links" in kwargs:
            if "sections" not in message:
                message["sections"] = []

            facts = []
            for link in kwargs["links"]:
                fact = {"type": "Fact", "name": link["text"] + ":",
                        "value": f"<a href='{link['url']}'>{link['url']}</a>"}
                facts.append(fact)
            section = {"activityTitle": "", "activitySubtitle": "",
                       "activityImage": "", "facts": facts, "text": ""}

            message["sections"].append(section)

        # Add Buttons
        if "buttons" in kwargs:
            actions = []
            for button in kwargs["buttons"]:
                actions.append({"@type": "OpenUri", "name": button["text"], "targets": [
                               {"os": "default", "uri": button["url"]}]})

            message["potentialAction"] = actions

        # Convert the message card to a JSON payload and return it
        payload = json.dumps(message)
        return payload
