from orbit_pypeline.lib.radar.costcenter import cost_center


def test_get(mocker):
    request = mocker.patch(
        'orbit_pypeline.lib.radar.common.request.get',
        return_value="test"
    )

    assert "test" == cost_center.get(
        {"buildSystemLogin": "test system", "productShortName": "test product"})

    request.assert_called_once_with(
        "CostCenter/get",
        {'buildSystemLogin': 'test system', 'productShortName': 'test product'},
        False
    )
