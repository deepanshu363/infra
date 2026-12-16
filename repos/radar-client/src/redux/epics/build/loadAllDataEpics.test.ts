import { AnyEpic } from '../../helpers/types';
import { Build } from '../../slices/build/types';
import { epicTester } from '../../../test/epicTester';
import { loadAllDataEpics } from './loadAllDataEpics';
import { PayloadAction } from '@reduxjs/toolkit';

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
const [
  loadRecordAndMilestonesEpic,
  loadPromotionsEpic,
  loadParametersEpic,
  loadDependenciesEpic,
  loadCoverageEpic,
  loadProtexEpic,
  loadQwietAiEpic,
  loadVerdirEpic,
  loadCoverityEpic,
  loadInteropEpic,
  loadTestsEpic,
] = loadAllDataEpics;

const a = FETCH_BUILD_FULFILLED({ ProductId: 123 } as Build);

epicTester({ loadRecordAndMilestonesEpic }, [
  {
    name: 'should load record and milestones',
    hot: ['a', { a }],
    output: ['(ab)', { a: FETCH_BUILD_RECORD(), b: FETCH_BUILD_MILESTONES() }],
  },
]);

const conditionalLoadTest = (
  epic: { [key: string]: AnyEpic },
  output: PayloadAction<any>,
  yes: any,
  no: any,
) =>
  epicTester(epic, [
    {
      name: 'should load',
      hot: ['a', { a }],
      output: ['a', { a: output }],
      state: { build: { report: { data: yes } } },
    },
    {
      name: 'should not load',
      hot: ['a', { a }],
      output: [''],
      state: { build: { report: { data: no } } },
    },
  ]);

conditionalLoadTest(
  { loadPromotionsEpic },
  FETCH_BUILD_PROMOTIONS(),
  { Promotions: 1 },
  { Promotions: 0 },
);

conditionalLoadTest(
  { loadParametersEpic },
  FETCH_BUILD_PARAMETERS(),
  { Parameters: 1 },
  { Parameters: 0 },
);

conditionalLoadTest(
  { loadDependenciesEpic },
  FETCH_BUILD_DEPENDENCIES(),
  { Dependencies: { Upstream: 0, Downstream: 1 } },
  { Dependencies: { Upstream: 0, Downstream: 0 } },
);

conditionalLoadTest(
  { loadDependenciesEpic },
  FETCH_BUILD_DEPENDENCIES(),
  { Dependencies: { Upstream: 1, Downstream: 0 } },
  { Dependencies: { Upstream: 0, Downstream: 0 } },
);

conditionalLoadTest(
  { loadCoverageEpic },
  FETCH_BUILD_COVERAGE(),
  { CodeCoverageScans: 1 },
  { CodeCoverageScans: 0 },
);

conditionalLoadTest(
  { loadProtexEpic },
  FETCH_BUILD_PROTEX(),
  { ProtexScans: 1 },
  { ProtexScans: 0 },
);

conditionalLoadTest(
  { loadQwietAiEpic },
  FETCH_BUILD_QWIETAI(),
  { QwietAiScans: 1 },
  { QwietAiScans: 0 },
);

conditionalLoadTest(
  { loadVerdirEpic },
  FETCH_BUILD_VERDIR(),
  { VerDirFailures: 0 },
  { VerDirFailures: null },
);

conditionalLoadTest(
  { loadCoverityEpic },
  FETCH_BUILD_COVERITY(),
  { CoverityOutstandingDefects: 0 },
  { CoverityOutstandingDefects: null },
);

conditionalLoadTest(
  { loadInteropEpic },
  FETCH_BUILD_INTEROP(),
  { InterTestOpResult: 'DUMMY' },
  { InterTestOpResult: '' },
);

conditionalLoadTest(
  { loadTestsEpic },
  FETCH_BUILD_TESTS(),
  { TestingResult: 'DUMMY' },
  { TestingResult: '' },
);
