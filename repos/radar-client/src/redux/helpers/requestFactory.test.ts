import { describe, expect, it, vi } from 'vitest';
import { requestFactory } from './requestFactory';
import { Api } from './types';

vi.mock('../../utilities/cookies', () => ({
  getToken: vi.fn().mockImplementation(() => 'TOKEN'),
}));

type SamplePayload = {
  id: number;
  value: string;
};

const body = { id: 123, value: 'DUMMY' };

const getRequest = {
  async: true,
  crossDomain: true,
  headers: {
    Authorization: 'Bearer TOKEN',
  },
  method: 'GET',
  responseType: 'json',
  timeout: 0,
  url: 'https://radar-dev.orbit.corp.entsec.com:8080/v1/api/controller/endpoint',
  withCredentials: false,
};

const postRequest = {
  ...getRequest,
  headers: {
    'Content-Type': 'application/json',
    Authorization: 'Bearer TOKEN',
  },
  method: 'POST',
  body: {},
};

describe('requestFactory()', () => {
  it('should create simple GET URL', () => {
    const url = 'controller/endpoint';
    expect(requestFactory('GET', url)).toEqual(getRequest);
  });
  it('should create GET URL with server root', () => {
    const url = 'https://radar-dev.orbit.corp.entsec.com:8080/v1/api/controller/endpoint';
    expect(requestFactory('GET', url)).toEqual(getRequest);
  });
  it('should create GET URL from Api object', () => {
    const provider: Api = {
      action: 'irrelevant',
      controller: 'Dummy',
      method: 'Method1',
    };
    expect(requestFactory('GET', provider)).toEqual({
      ...getRequest,
      url: 'https://radar-dev.orbit.corp.entsec.com:8080/v1/api/Dummy/Method1',
    });
  });
  it('should create GET URL with query', () => {
    const url = (payload: SamplePayload) =>
      `controller/endpoint?id=${payload.id}&value=${payload.value}`;
    expect(requestFactory('GET', url, body)).toEqual({
      ...getRequest,
      url: 'https://radar-dev.orbit.corp.entsec.com:8080/v1/api/controller/endpoint?id=123&value=DUMMY',
    });
  });
  it('should create simple POST URL', () => {
    const url = 'controller/endpoint';
    expect(requestFactory('POST', url)).toEqual(postRequest);
  });
  it('should create simple POST URL with payload', () => {
    const url = `controller/endpoint`;
    expect(requestFactory('POST', url, body)).toEqual({
      ...postRequest,
      body,
    });
  });
  it('should create simple POST URL with payload and partial query', () => {
    const url = (payload: SamplePayload) => `controller/endpoint?id=${payload.id}`;
    expect(requestFactory('POST', url, body)).toEqual({
      ...postRequest,
      body,
      url: 'https://radar-dev.orbit.corp.entsec.com:8080/v1/api/controller/endpoint?id=123',
    });
  });
});
