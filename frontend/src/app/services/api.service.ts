import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { CreateRoomResponse, JoinRoomResponse, RoomView } from '../types';

/** Thin wrapper around the lobby REST endpoints. */
@Injectable({ providedIn: 'root' })
export class ApiService {
  private http = inject(HttpClient);

  createRoom(
    nickname: string,
    roundsToPlay: number,
    difficulty: 'EASY' | 'MEDIUM' | 'HARD',
  ): Promise<CreateRoomResponse> {
    return firstValueFrom(
      this.http.post<CreateRoomResponse>('/api/rooms', { nickname, roundsToPlay, difficulty }),
    );
  }

  joinRoom(roomId: string, nickname: string): Promise<JoinRoomResponse> {
    return firstValueFrom(
      this.http.post<JoinRoomResponse>(`/api/rooms/${roomId}/join`, { nickname }),
    );
  }

  viewRoom(roomId: string): Promise<RoomView> {
    return firstValueFrom(this.http.get<RoomView>(`/api/rooms/${roomId}`));
  }

  startGame(roomId: string, hostToken: string): Promise<RoomView> {
    return firstValueFrom(
      this.http.post<RoomView>(
        `/api/rooms/${roomId}/start`,
        {},
        { headers: new HttpHeaders({ 'X-Player-Token': hostToken }) },
      ),
    );
  }

  addBot(roomId: string, hostToken: string): Promise<RoomView> {
    return firstValueFrom(
      this.http.post<RoomView>(
        `/api/rooms/${roomId}/bot`,
        {},
        { headers: new HttpHeaders({ 'X-Player-Token': hostToken }) },
      ),
    );
  }
}
