import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  CANCEL_FETCH_BUILDS,
  FETCH_BUILDS,
  FETCH_BUILDS_FULFILLED,
  FETCH_BUILDS_REJECTED,
} from '../../slices/builds';
import { parseFilter } from '../../slices/builds/helpers';
import { BuildsRequest, Location } from '../../slices/builds/types';
import { RootState } from '../../store';

/**
 * Create the payload object to send to the server based on the redux state.
 * This way of constructing the payload avoid all sorts of awkward setups
 * with useEffect in the component and avoids unnecessary re-renders when
 * an action is dispatched.
 *
 * @param payload The action payload. This contains the location data when
 * a builds table is first shown. On any subsequent call it will be `undefined`.
 * @param state The redux state.
 *
 * @returns The payload to send to the server
 */
export const mapStateToPayload = (
  payload: Location | undefined,
  state: RootState,
): BuildsRequest & Location => {
  let location: Location;
  if (payload) {
    location = payload;
  } else {
    location = state.builds.location!;
  }
  return {
    ...location,
    sortColumn: state.builds.sortColumn,
    sortAscending: state.builds.sortAscending,
    skip: state.builds.pager.number * state.builds.pager.size,
    take: state.builds.pager.size,
    filters: parseFilter(state.builds.filter, state.builds.columns),
  };
};

export const fetchBuildsEpic = ajaxPostEpicFactory(
  payload => `build/GetBuildsForComponent${payload?.version ? 'Version' : ''}`,
  FETCH_BUILDS,
  FETCH_BUILDS_FULFILLED,
  FETCH_BUILDS_REJECTED,
  CANCEL_FETCH_BUILDS,
  mapStateToPayload,
);
