__copyright__ = "Copyright 2022, Trellix"
__author__ = "Shravan.bommu@trellix.com"

import unittest
from lib.cda.bls.services import BLSApi


class TestBlsApiLib(unittest.TestCase):
    def setUp(self):
        self.bls_api_obj = BLSApi()

    def test_get_projects(self):
        project_params = ["BlsProjectId", "BlsProjectName", "UnderSystem", "Location", "Description",
                          "ParentProjectName", "bHide"]
        response = self.get_a_project()

        for key, value in response.items():
            assert key in project_params

    def test_get_project_by_name(self):
        response = self.get_a_project()
        project_name = response["BlsProjectName"]
        project_id = response["BlsProjectId"]
        response = self.bls_api_obj.get_project_by_name(project_name)
        assert response.get("response").get("BlsProjectId") == project_id
        assert response.get("response").get("BlsProjectName") == project_name

    def test_get_builds_by_project_name(self):
        response = self.get_a_project()
        project_name = response["BlsProjectName"]
        num_of_builds = 2
        response = self.bls_api_obj.get_builds(project_name=project_name, num=num_of_builds)
        assert len(response.get("response")) == num_of_builds

    def test_get_builds_by_project_name_and_attr_version(self):
        response = self.bls_api_obj.get_builds(project_name="EPO_Full", attr_version="5.10")
        assert len(response.get("response")) == 1

    def test_get_builds_by_project_name_and_attr_version_num(self):
        response = self.bls_api_obj.get_builds(project_name="EPO_Full", num=2, attr_version="5.6")
        assert len(response.get("response")) == 2

    def test_get_builds_by_project_name_and_attr_version_promo_state(self):
        response = self.bls_api_obj.get_builds(project_name="EPO_Full", promo_state=500, attr_version="5.10")
        assert len(response.get("response")) == 1

    def test_get_builds_by_project_name_and_attr_version_promo_state_num(self):
        response = self.bls_api_obj.get_builds(project_name="EPO_Full", num=2,  promo_state=100, attr_version="5.10")
        assert len(response.get("response")) == 2

    def test_get_versions_by_project_name(self):
        response = self.bls_api_obj.get_versions_by_project_name("MVISION_EPO")
        assert len(response.get("response")) > 0

    def test_get_latest_version(self):
        response = self.bls_api_obj.get_latest_version(project_name="MVISION_EPO")
        assert type(response.get("response")) is type("string")

    def test_get_latest_version_project_name(self):
        response = self.bls_api_obj.get_latest_version(project_name="HIP_Client")
        assert type(response.get("response")) is type("string")

    def get_a_project(self):
        response = self.bls_api_obj.get_projects()
        return response["response"][0]


if __name__ == '__main__':
    unittest.main()
