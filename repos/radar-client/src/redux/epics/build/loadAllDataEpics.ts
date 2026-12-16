import { AnyAction } from '@reduxjs/toolkit';
import {
  FETCH_BUILD_COVERAGE,
  FETCH_BUILD_COVERITY,
  FETCH_BUILD_DEPENDENCIES,
  FETCH_BUILD_FULFILLED,
  FETCH_BUILD_INTEROP,
  FETCH_BUILD_MILESTONES,
  FETCH_BUILD_PARAMETERS,
  FETCH_BUILD_PROMOTIONS,
  FETCH_BUILD_PROTEX,
  FETCH_BUILD_QWIETAI,
  FETCH_BUILD_RECORD,
  FETCH_BUILD_TESTS,
  FETCH_BUILD_VERDIR,
} from '../../slices/build';
import { filter, mergeMap } from 'rxjs/operators';
import { Observable } from 'rxjs';
import { mapActionsWithoutPayloads } from '../../helpers/mapEpicFactory';

export const loadAllDataEpics = [
  (action$: Observable<AnyAction>) =>
    action$.pipe(
      filter(FETCH_BUILD_FULFILLED.match),
      mergeMap(() => [FETCH_BUILD_RECORD(), FETCH_BUILD_MILESTONES()]),
    ),
  mapActionsWithoutPayloads(
    FETCH_BUILD_FULFILLED,
    FETCH_BUILD_PROMOTIONS,
    (_, state) => state.build.report.data.Promotions > 0,
  ),
  mapActionsWithoutPayloads(
    FETCH_BUILD_FULFILLED,
    FETCH_BUILD_PARAMETERS,
    (_, state) => state.build.report.data.Parameters > 0,
  ),
  mapActionsWithoutPayloads(FETCH_BUILD_FULFILLED, FETCH_BUILD_DEPENDENCIES, (_, state) => {
    const dependencies = state.build.report.data.Dependencies;
    return dependencies.Upstream + dependencies.Downstream > 0;
  }),
  mapActionsWithoutPayloads(
    FETCH_BUILD_FULFILLED,
    FETCH_BUILD_COVERAGE,
    (_, state) => state.build.report.data.CodeCoverageScans > 0,
  ),
  mapActionsWithoutPayloads(
    FETCH_BUILD_FULFILLED,
    FETCH_BUILD_PROTEX,
    (_, state) => state.build.report.data.ProtexScans > 0,
  ),
  mapActionsWithoutPayloads(
    FETCH_BUILD_FULFILLED,
    FETCH_BUILD_QWIETAI,
    (_, state) => state.build.report.data.QwietAiScans > 0,
  ),
  mapActionsWithoutPayloads(
    FETCH_BUILD_FULFILLED,
    FETCH_BUILD_VERDIR,
    (_, state) => state.build.report.data.VerDirFailures !== null,
  ),
  mapActionsWithoutPayloads(
    FETCH_BUILD_FULFILLED,
    FETCH_BUILD_COVERITY,
    (_, state) => state.build.report.data.CoverityOutstandingDefects !== null,
  ),
  mapActionsWithoutPayloads(FETCH_BUILD_FULFILLED, FETCH_BUILD_INTEROP, (_, state) =>
    Boolean(state.build.report.data.InterTestOpResult),
  ),
  mapActionsWithoutPayloads(FETCH_BUILD_FULFILLED, FETCH_BUILD_TESTS, (_, state) =>
    Boolean(state.build.report.data.TestingResult),
  ),
];
