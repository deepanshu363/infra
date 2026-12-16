import { LOGOUT } from '../../redux/actions/user';
import { Redirect } from 'wouter';
import { useDispatch } from 'react-redux';
import { useEffect } from 'react';

export const SignOut = () => {
  const dispatch = useDispatch();
  useEffect(() => {
    dispatch(LOGOUT());
  }, [dispatch]);
  return <Redirect to="/Auth/SignIn" />;
};
