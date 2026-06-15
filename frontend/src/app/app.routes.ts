import { Routes } from '@angular/router';
import { HomeComponent } from './pages/home.component';
import { RoomComponent } from './pages/room.component';

export const routes: Routes = [
  { path: '', component: HomeComponent },
  { path: 'room/:id', component: RoomComponent },
  { path: '**', redirectTo: '' },
];
