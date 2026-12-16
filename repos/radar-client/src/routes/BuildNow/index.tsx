import Loading from '../Common/Loading';
import { Branches } from './Branches';
import { Error } from './Error';
import { List } from '../Common/List/List';
import { ListHeader } from '../Common/List/ListHeader';
import { MultibranchStep } from './MultibranchStep';
import { Parameters } from './Parameters/Parameters';
import { RESET_BUILD_NOW, SET_BUILD_NOW_STEP, SET_SELECTED_JOB } from '../../redux/slices/buildNow';
import { ShowIf } from '../Utility/Show';
import { Step } from '../Common/Wizard/Step';
import { Success } from './Success';
import { useDispatch } from 'react-redux';
import { useEffect } from 'react';
import { WithLoading } from '../Utility/WithLoading';
import { Wizard } from '../Common/Wizard/Wizard';
import { WithDisabled } from '../Common/Form/WithDisabled';
import { FETCH_JOBS } from '../../redux/slices/jobs';

type BuildNowProps = {
  product: string;
  component: string;
};

/**
 * The "build now" wizard used to trigger a build job
 *
 * @param props The component props
 * @param props.product The product short name
 * @param props.component The component short name
 */
export const BuildNow = ({ product, component }: BuildNowProps) => {
  const dispatch = useDispatch();
  useEffect(() => {
    dispatch(FETCH_JOBS({ product, component }));
    return () => {
      dispatch(RESET_BUILD_NOW());
    };
  }, [dispatch, product, component]);
  return (
    <WithDisabled selector={state => state.buildNow.building}>
      <WithLoading
        what="jobs"
        selector={state => state.jobs.jobs.fetching}
        error={state => state.jobs.jobs.error}
        style={{ margin: 20 }}
      >
        <Wizard>
          <Step n={0} action={SET_BUILD_NOW_STEP} padding={0}>
            <List
              what="job"
              select={SET_SELECTED_JOB}
              selected={state => state.buildNow.id}
              selector={state => state.jobs.jobs.data}
              value={j => j.Id}
              label={j => j.Name}
            />
          </Step>
          <ShowIf value={state => state.buildNow.id > 0}>
            <ShowIf value={state => state.buildNow.multibranch}>
              <MultibranchStep n={1}>
                <Branches />
              </MultibranchStep>
            </ShowIf>
            <ShowIf value={state => !state.buildNow.multibranch || state.buildNow.branch !== ''}>
              <MultibranchStep n={2}>
                <Parameters />
              </MultibranchStep>
            </ShowIf>
          </ShowIf>
          <ShowIf value={state => state.buildNow.building}>
            <MultibranchStep n={3}>
              <ListHeader>
                <Loading />
              </ListHeader>
            </MultibranchStep>
          </ShowIf>
          <ShowIf value={state => Boolean(state.buildNow.error)}>
            <MultibranchStep n={3}>
              <Error />
            </MultibranchStep>
          </ShowIf>
          <ShowIf value={state => Boolean(state.buildNow.url)}>
            <MultibranchStep n={3}>
              <Success />
            </MultibranchStep>
          </ShowIf>
        </Wizard>
      </WithLoading>
    </WithDisabled>
  );
};
