import { Button } from 'react-bootstrap';
import { PayloadAction } from '@reduxjs/toolkit';
import { useDispatch } from 'react-redux';

type CreateProps = {
  action: PayloadAction<number | undefined>;
};

export const Create = ({ action }: CreateProps) => {
  const dispatch = useDispatch();
  return (
    <Button style={{ marginRight: 7 }} onClick={() => dispatch(action)}>
      <span className="hidden-sm">New</span> +
    </Button>
  );
};
