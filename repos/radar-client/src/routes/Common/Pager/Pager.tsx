import pager, { Item } from 'split-page-numbers';
import { AnyAction } from '@reduxjs/toolkit';
import { Page } from './Page';
import { PagerState } from './types';
import { PageSize } from './PageSize';
import { Pagination } from 'react-bootstrap';
import { RootState } from '../../../redux/store';
import { useAppSelector } from '../../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { useEffect } from 'react';

type PagerProps = {
  actions: {
    size: (payload: number) => AnyAction;
    number: (payload: number) => AnyAction;
    focus: (payload: Item | undefined) => AnyAction;
  };
  count: (state: RootState) => number;
  selector: (state: RootState) => PagerState;
};

export const Pager = ({ actions, count, selector }: PagerProps) => {
  const dispatch = useDispatch();
  const _count = useAppSelector(count);
  const { number, size, focus } = useAppSelector(selector);
  const totalPages = Math.ceil(_count / size);
  const items = pager(totalPages, number, { focus });
  useEffect(() => {
    // If we are on a page number that is greater than the total number of pages
    // (this can happen if some items are removed or after the background refresh of the table),
    // then set the pagination to the last page.
    if (number >= totalPages) {
      // `number` starts at 0 (it's the index)
      // `totalPages` starts at 1 (it's the count)
      dispatch(actions.number(Math.max(0, totalPages - 1)));
    }
  }, [number, totalPages]);
  if (_count <= 10) {
    return null;
  }
  return (
    <div style={{ marginBottom: 15 }}>
      <Pagination style={{ float: 'left', margin: '0 15px 0' }}>
        {items.map(item => (
          <Page key={item.key} item={item} number={actions.number} focus={actions.focus} />
        ))}
      </Pagination>
      <PageSize action={actions.size} size={state => selector(state).size} />
      <div style={{ clear: 'both' }}></div>
    </div>
  );
};
