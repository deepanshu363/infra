Feature: CDA API Services

Scenario Outline: Run Automation using createPOD API for python3 migratation validation
  Given the http connection is ready for the CDA
  When the user requested to automation of <config_id> and <test_name>
  Then the job created for the user
  Examples:
  |config_id     |test_name             |
  |16417         |"INSTALL_UPGRADE.py"  |
  |16436         |"EDE_ASAP.py"         |
  |16494         |"EDE_ASAP.py"         |
  |16495         |"EDE_ASAP.py"         |
