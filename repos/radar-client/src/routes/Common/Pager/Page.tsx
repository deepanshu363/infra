import { AnyAction } from '@reduxjs/toolkit';
import { Item } from 'split-page-numbers';
import { Pagination } from 'react-bootstrap';
import { useDispatch } from 'react-redux';

type PageProps = {
  item: Item;
  number: (payload: number) => AnyAction;
  focus: (payload: Item | undefined) => AnyAction;
};

export const Page = ({ item, number, focus }: PageProps) => {
  const dispatch = useDispatch();
  if (item.isGap()) {
    return <Pagination.Ellipsis onClick={() => dispatch(focus(item))} />;
  }
  return (
    <Pagination.Item
      active={item.isCurrent}
      onClick={() => {
        dispatch(number(item.asNumber().value));
      }}
    >
      {item.key}
    </Pagination.Item>
  );
};
