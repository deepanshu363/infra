import { Body } from './Table/Body';
import { BuildNowButton } from './ActionBar/BuildNowButton';
import { BuildsFilter } from './ActionBar/BuildsFilter';
import {
  BUILDS_TABLE_RESET,
  BUILDS_TABLE_SET_PAGE_FOCUS,
  BUILDS_TABLE_SET_PAGE_NUMBER,
  BUILDS_TABLE_SET_PAGE_SIZE,
  CANCEL_FETCH_BUILDS,
  FETCH_BUILDS,
} from '../../redux/slices/builds';
import { Header } from './Table/Header';
import { HorizontallyScrollable } from '../Common/HorizontallyScrollable';
import { Message } from '../Common/Message';
import { Pager } from '../Common/Pager/Pager';
import { Table } from 'react-bootstrap';
import { useAppSelector } from '../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { useEffect } from 'react';
import { useProductRouteParams } from '../../hooks/useRouteParams';

export const BuildsTable = () => {
  const dispatch = useDispatch();
  const haveBuilds = useAppSelector(state => !!state.builds.builds);
  const count = useAppSelector(state => state.builds.count);
  const { product, component, version } = useProductRouteParams();

  // on load and url change
  useEffect(() => {
    dispatch(BUILDS_TABLE_RESET());
    dispatch(FETCH_BUILDS({ product, component, version }));
  }, [dispatch, product, component, version]);

  // cleanup on unmount
  useEffect(
    () => () => {
      dispatch(CANCEL_FETCH_BUILDS());
      dispatch(BUILDS_TABLE_RESET());
    },
    [dispatch],
  );

  if (haveBuilds) {
    return (
      <>
        <div style={{ padding: 15, display: 'flex' }}>
          <BuildNowButton />
          <BuildsFilter />
        </div>
        {count ? (
          <HorizontallyScrollable style={{ marginBottom: 15 }}>
            <Table
              id="builds-table"
              striped
              hover
              style={{ marginBottom: 0, fontSize: 13, maxWidth: 'unset' }}
            >
              <Header />
              <Body />
            </Table>
          </HorizontallyScrollable>
        ) : (
          <Message variant="info" style={{ margin: 15 }}>
            There are no builds to display.
          </Message>
        )}
        <Pager
          actions={{
            focus: BUILDS_TABLE_SET_PAGE_FOCUS,
            number: BUILDS_TABLE_SET_PAGE_NUMBER,
            size: BUILDS_TABLE_SET_PAGE_SIZE,
          }}
          count={state => state.builds.count}
          selector={state => state.builds.pager}
        />
      </>
    );
  } else {
    return null;
  }
};
