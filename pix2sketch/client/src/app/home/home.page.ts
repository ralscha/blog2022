import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import {
  IonButton,
  IonContent,
  IonHeader,
  IonIcon,
  IonProgressBar,
  IonTitle,
  IonToolbar,
} from '@ionic/angular';

import { HttpClient } from '@angular/common/http';
import { environment } from '../../environments/environment';
import { finalize } from 'rxjs';
import { addIcons } from 'ionicons';
import { cameraOutline } from 'ionicons/icons';

interface SketchResponse {
  description: string;
  imageBase64: string;
}

@Component({
  changeDetection: ChangeDetectionStrategy.Eager,
  selector: 'app-home',
  templateUrl: 'home.page.html',
  styleUrl: './home.page.scss',
  imports: [IonHeader, IonToolbar, IonTitle, IonContent, IonButton, IonIcon, IonProgressBar],
})
export class HomePage {
  readonly imageData = signal<string | undefined>(undefined);
  readonly error = signal<string | undefined>(undefined);
  readonly sketchResponse = signal<SketchResponse | undefined>(undefined);
  readonly processing = signal(false);
  private readonly httpClient = inject(HttpClient);

  constructor() {
    addIcons({ cameraOutline });
  }

  selectImage() {
    this.error.set(undefined);
    this.imageData.set(undefined);
    this.sketchResponse.set(undefined);

    const input = document.createElement('input');
    input.type = 'file';
    input.accept = 'image/*';
    input.onchange = () => {
      const file = input.files![0];
      this.imageData.set(URL.createObjectURL(file));
      const reader = new FileReader();
      reader.onload = () => {
        if (reader.result instanceof ArrayBuffer) {
          this.postRequest(reader.result);
        }
      };
      reader.readAsArrayBuffer(file);
    };
    input.click();
  }

  postRequest(image: ArrayBuffer) {
    this.processing.set(true);
    this.httpClient
      .post<SketchResponse>(`${environment.SERVER_URL}/sketch`, image)
      .pipe(finalize(() => this.processing.set(false)))
      .subscribe({
        next: (response) => {
          this.sketchResponse.set(response);
        },
        error: (error) => {
          console.log(error);
          this.error.set(error.message);
        },
      });
  }
}
