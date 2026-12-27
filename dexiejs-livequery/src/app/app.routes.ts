import { Routes } from '@angular/router';
import { TodoResolver } from './todo/todo.resolver';

export const routes: Routes = [
  {
    path: '',
    redirectTo: 'todo',
    pathMatch: 'full',
  },
  {
    path: 'todo',
    loadComponent: () => import('./todo/list/list.page').then(m => m.ListPage),
  },
  {
    path: 'todo/edit',
    children: [
      {
        path: ':id',
        loadComponent: () => import('./todo/edit/edit.page').then(m => m.EditPage),
        resolve: {
          todo: TodoResolver,
        },
      },
      {
        path: '',
        loadComponent: () => import('./todo/edit/edit.page').then(m => m.EditPage),
        resolve: {
          todo: TodoResolver,
        },
      },
    ],
  },
  { path: '**', redirectTo: 'todo' },
];
