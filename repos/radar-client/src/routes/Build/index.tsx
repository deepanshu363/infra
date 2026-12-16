import { Banner } from './Banner';
import { Coverage } from './Coverage';
import { Coverity } from './Coverity';
import { Dependencies } from './Dependencies';
import { Details } from './Details';
import { FETCH_BUILD, RESET_BUILD } from '../../redux/slices/build';
import { HashRoute } from '../Routing/Hash/HashRoute';
import { HashRoutes } from '../Routing/Hash/HashRoutes';
import { Interop } from './Interop';
import { Logs } from './Logs';
import { Milestones } from './Milestones';
import { Page } from '../Common/Layout/Page';
import { Protex } from './Protex';
import { QwietAi } from './QwietAi';
import { SetActivePath } from '../Navigation/SetActivePath';
import { Tests } from './Tests';
import { useBuildRouteParams } from '../../hooks/useRouteParams';
import { useDispatch } from 'react-redux';
import { useEffect } from 'react';
import { useReload } from '../Common/Layout/Reload/useReload';
import { Verdir } from './Verdir';
import { WIDTH } from '../../styles/sizes';
import { WithDelay } from '../Utility/WithDelay';
import { WithLoading } from '../Utility/WithLoading';

/**
 * Build page. Contains all the build tabs.
 */
export const Build = () => {
  const dispatch = useDispatch();
  const { product, component, version, branch, build } = useBuildRouteParams();
  useEffect(() => {
    dispatch(FETCH_BUILD({ product, component, version, branch, build }));
    return () => {
      dispatch(RESET_BUILD());
    };
  }, [dispatch, product, component, version, branch, build]);
  const params = useBuildRouteParams();
  useReload('build', FETCH_BUILD(params), state => state.build.fetching);
  return (
    <WithDelay>
      <Page minWidth={WIDTH.wide}>
        <SetActivePath />
        <Banner />
        <WithLoading
          what="build"
          selector={state => state.build.report.fetching}
          error={state => state.build.report.error}
        >
          <HashRoutes>
            <HashRoute title="Details" subtitle={state => state.build.report.data.BuildResult}>
              <Details />
            </HashRoute>
            <HashRoute
              title="Milestones"
              subtitle={state => state.build.report.data.Promotions}
              item="promotion"
            >
              <Milestones />
            </HashRoute>
            <HashRoute
              title="Dependencies"
              subtitle={state => {
                const dependencies = state.build.report.data.Dependencies;
                if (dependencies.Upstream + dependencies.Downstream > 0) {
                  return `\u1403${dependencies.Upstream} \u2013 \u1401${dependencies.Downstream}`;
                } else {
                  return '\u2013';
                }
              }}
            >
              <Dependencies />
            </HashRoute>
            <HashRoute
              title="VerDir"
              subtitle={state => state.build.report.data.VerDirFailures ?? ''}
              item="failure"
            >
              <Verdir />
            </HashRoute>
            <HashRoute
              title="Coverity"
              subtitle={state => state.build.report.data.CoverityOutstandingDefects ?? ''}
              item="defect"
            >
              <Coverity />
            </HashRoute>
            <HashRoute
              title="QwietAi"
              subtitle={state => state.build.report.data.QwietAiScans}
              item="scan"
            >
              <QwietAi />
            </HashRoute>
            <HashRoute title="Tests" subtitle={state => state.build.report.data.TestingResult}>
              <Tests />
            </HashRoute>
            <HashRoute
              title="InterOp"
              subtitle={state => state.build.report.data.InterTestOpResult}
            >
              <Interop />
            </HashRoute>
            <HashRoute
              title="Coverage"
              subtitle={state => state.build.report.data.CodeCoverageScans}
              item="scan"
            >
              <Coverage />
            </HashRoute>
            <HashRoute
              title="Protex"
              subtitle={state => state.build.report.data.ProtexScans}
              item="scan"
            >
              <Protex />
            </HashRoute>
            <HashRoute title="Logs">
              <Logs />
            </HashRoute>
          </HashRoutes>
        </WithLoading>
      </Page>
    </WithDelay>
  );
};
