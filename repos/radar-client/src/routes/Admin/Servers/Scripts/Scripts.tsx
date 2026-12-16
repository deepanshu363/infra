import Loading from '../../../Common/Loading';
import {
  FETCH_SCRIPTS,
  RESET_SCRIPTS,
  SET_SCRIPTS_STEP,
  SET_SELECTED_SCRIPT,
} from '../../../../redux/slices/scripts';
import { Error } from './Error';
import { List } from '../../../Common/List/List';
import { Parameters } from './Parameters';
import { Results } from './Results';
import { ShowIf } from '../../../Utility/Show';
import { Step } from '../../../Common/Wizard/Step';
import { useDispatch } from 'react-redux';
import { useEffect } from 'react';
import { WithLoading } from '../../../Utility/WithLoading';
import { Wizard } from '../../../Common/Wizard/Wizard';
import { WithDisabled } from '../../../Common/Form/WithDisabled';

/**
 * The server scripts execution wizard
 */
export const Scripts = () => {
  const dispatch = useDispatch();
  useEffect(() => {
    dispatch(FETCH_SCRIPTS());
    return () => {
      dispatch(RESET_SCRIPTS());
    };
  }, [dispatch]);
  return (
    <WithDisabled selector={state => state.scripts.executing}>
      <WithLoading
        what="scripts"
        selector={state => state.scripts.fetching}
        error={state => state.scripts.error}
      >
        <Wizard>
          <Step n={0} action={SET_SCRIPTS_STEP} padding={0}>
            <List
              what="script"
              select={(item: string) => SET_SELECTED_SCRIPT(item)}
              selected={state => state.scripts.scriptName}
              selector={state => state.scripts.scripts.map(script => script.Name)}
              label={i => i}
              value={i => i}
            />
          </Step>
          <ShowIf value={state => Boolean(state.scripts.scriptName)}>
            <Step n={1} action={SET_SCRIPTS_STEP}>
              <Parameters />
            </Step>
          </ShowIf>
          <ShowIf value={state => state.scripts.executing}>
            <Step n={2} action={SET_SCRIPTS_STEP}>
              <Loading />
            </Step>
          </ShowIf>
          <ShowIf value={state => Boolean(state.scripts.results.error)}>
            <Step n={2} action={SET_SCRIPTS_STEP}>
              <Error />
            </Step>
          </ShowIf>
          <ShowIf value={state => Boolean(state.scripts.results.success.length)}>
            <Step n={2} action={SET_SCRIPTS_STEP}>
              <Results />
            </Step>
          </ShowIf>
        </Wizard>
      </WithLoading>
    </WithDisabled>
  );
};
