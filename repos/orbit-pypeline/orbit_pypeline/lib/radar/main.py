from orbit_pypeline.lib.radar.build import create_build, \
    set_antivirus_dat_ver, \
    set_node, \
    get_build_milestone_history, \
    set_build_record, \
    set_build_step, \
    set_build_milestone, \
    set_artifactory_url, \
    set_build_result , \
    set_update_build_trend_report_milestone, \
    set_retain_build_permanently, \
    set_build_log, \
    set_update_whitelist_status, \
    set_avscan_status, \
    get_artifacts
from orbit_pypeline.lib.radar.bom import add_code_export, \
    add_ecm_dependency, \
    add_orbit_dependency, \
    add_symbol_transaction, \
    create_bom, \
    lock_bom, \
    set_agent, \
    set_av_dat_version, \
    set_ecm_mock_master_record
from orbit_pypeline.lib.radar.codecoverage import set_code_coverage_results
from orbit_pypeline.lib.radar.coverity import set_coverity_results
from orbit_pypeline.lib.radar.interop import create_interop_test_record, \
    set_interop_test_case_result, \
    set_interop_test_record_result, \
    set_interop_test_suite_result
from orbit_pypeline.lib.radar.protex import set_protex_results
from orbit_pypeline.lib.radar.test import create_test_record, \
    set_test_case_result, \
    set_test_record_result
from orbit_pypeline.lib.radar.verdir import set_verdir_results
from orbit_pypeline.lib.common.env import add_argument as add_environment


def help(parser):
    parser.print_help()
    exit(1)


def add_parser(subparsers):
    parser = subparsers.add_parser(
        'radar',
        description='Commands for integration with Radar'
    )
    add_environment(parser)
    parser.set_defaults(func=lambda _: help(parser))
    innerparsers = parser.add_subparsers()
    # BOM
    add_code_export.add_parser(innerparsers)
    add_ecm_dependency.add_parser(innerparsers)
    add_orbit_dependency.add_parser(innerparsers)
    add_symbol_transaction.add_parser(innerparsers)
    create_bom.add_parser(innerparsers)
    lock_bom.add_parser(innerparsers)
    set_agent.add_parser(innerparsers)
    set_av_dat_version.add_parser(innerparsers)
    set_ecm_mock_master_record.add_parser(innerparsers)
    # BUILD
    create_build.add_parser(innerparsers)
    get_build_milestone_history.add_parser(innerparsers)
    # CODE COVERAGE
    set_code_coverage_results.add_parser(innerparsers)
    # COVERITY
    set_coverity_results.add_parser(innerparsers)
    # INTEROP
    create_interop_test_record.add_parser(innerparsers)
    set_interop_test_case_result.add_parser(innerparsers)
    set_interop_test_record_result.add_parser(innerparsers)
    set_interop_test_suite_result.add_parser(innerparsers)
    # PROTEX
    set_protex_results.add_parser(innerparsers)
    # TEST
    create_test_record.add_parser(innerparsers)
    set_test_case_result.add_parser(innerparsers)
    set_test_record_result.add_parser(innerparsers)
    # VERDIR
    set_verdir_results.add_parser(innerparsers)
    # Build
    set_build_record.add_parser(innerparsers)
    set_build_step.add_parser(innerparsers)
    set_build_milestone.add_parser(innerparsers)
    set_artifactory_url.add_parser(innerparsers)
    set_build_result.add_parser(innerparsers)
    set_update_build_trend_report_milestone.add_parser(innerparsers)
    set_retain_build_permanently.add_parser(innerparsers)
    set_build_log.add_parser(innerparsers)
    set_update_whitelist_status.add_parser(innerparsers)
    set_avscan_status.add_parser(innerparsers)
    set_node.add_parser(innerparsers)
    set_antivirus_dat_ver.add_parser(innerparsers)
    get_artifacts.add_parser(innerparsers)
