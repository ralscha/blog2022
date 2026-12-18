import { Component, inject, OnInit, computed, signal } from '@angular/core';

import { HttpClient } from '@angular/common/http';
import { SwPush } from '@angular/service-worker';
import { firstValueFrom, lastValueFrom } from 'rxjs';
import { environment } from '../environments/environment';

@Component({
  selector: 'app-root',
  templateUrl: 'app.component.html',
  styleUrls: ['app.component.css'],
})
export class AppComponent implements OnInit {
  readonly #httpClient = inject(HttpClient);
  readonly #swPush = inject(SwPush);
  readonly #currentSubscription = signal<PushSubscription | null>(null);
  readonly subscribed = computed(() => this.#currentSubscription() !== null);
  readonly permissionDenied = signal(false);

  // On iOS, Web Push is only available to installed web apps.
  readonly webPushSupported =
    this.#swPush.isEnabled && (!('standalone' in navigator) || navigator.standalone === true);

  async ngOnInit() {
    if (!this.webPushSupported) {
      return;
    }
    const subscription = await firstValueFrom(this.#swPush.subscription);
    if (subscription) {
      this.#currentSubscription.set(subscription);
      await this.register(subscription);
    }
  }

  async subscribe() {
    const serverPublicKey = await lastValueFrom(
      this.#httpClient.get(`${environment.SERVER_URL}/publicKey`, { responseType: 'text' }),
    );

    let subscription: PushSubscription;
    try {
      subscription = await this.#swPush.requestSubscription({ serverPublicKey });
    } catch (e) {
      console.error(e);
      this.permissionDenied.set(true);
      return;
    }

    await this.register(subscription);
    this.#currentSubscription.set(subscription);
  }

  private register(subscription: PushSubscription) {
    return lastValueFrom(
      this.#httpClient.post(`${environment.SERVER_URL}/subscribe`, subscription),
    );
  }

  async unsubscribe() {
    const subscription = this.#currentSubscription();
    if (subscription) {
      await subscription.unsubscribe();
      await lastValueFrom(
        this.#httpClient.post(`${environment.SERVER_URL}/unsubscribe`, subscription),
      );
      this.#currentSubscription.set(null);
    }
  }
}
