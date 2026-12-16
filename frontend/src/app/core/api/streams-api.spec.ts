import { TestBed } from '@angular/core/testing';
import { HttpErrorResponse, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';

import { Stream } from './models';
import { StreamsApi, errorMessage } from './streams-api';

describe('StreamsApi', () => {
  let api: StreamsApi;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    api = TestBed.inject(StreamsApi);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('unwraps the paged list of streams', () => {
    let result: Stream[] | undefined;
    api.list().subscribe((streams) => (result = streams));

    const stream = { id: '1', platform: 'TWITCH', externalId: 'kamet0' } as Stream;
    http.expectOne('/api/streams?size=100').flush({ content: [stream], page: {} });

    expect(result).toEqual([stream]);
  });

  it('posts the pasted URL', () => {
    api.createFromUrl('https://kick.com/xqc').subscribe();

    const req = http.expectOne('/api/streams/from-url');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ url: 'https://kick.com/xqc' });
    req.flush({});
  });

  it('starts and stops monitoring with POST and DELETE', () => {
    api.startMonitoring('42').subscribe();
    api.stopMonitoring('42').subscribe();

    const [start, stop] = http.match('/api/streams/42/monitoring');
    expect(start.request.method).toBe('POST');
    expect(stop.request.method).toBe('DELETE');
    start.flush({ active: true });
    stop.flush({ active: false });
  });
});

describe('errorMessage', () => {
  it('shows the backend explanation when there is one', () => {
    const error = new HttpErrorResponse({ status: 400, error: { detail: 'Live chat monitoring is not available for KICK yet' } });
    expect(errorMessage(error)).toBe('Live chat monitoring is not available for KICK yet');
  });

  it('explains when the backend is down', () => {
    expect(errorMessage(new HttpErrorResponse({ status: 0 }))).toContain('cannot be reached');
  });
});
