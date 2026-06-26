import {Component, inject} from '@angular/core';
import {ApiService} from '../../services/api.service';
import {NewConfigComponent} from '../new-config-component/new-config-component';

@Component({
  selector: 'app-main',
  imports: [NewConfigComponent],
  template: `
    <h2>Game</h2>
    @if (api.error()) { <p style="color:red">{{ api.error() }}</p> }
    <app-new-config-component/>
  `
})
export class MainComponent {
  api = inject(ApiService);
}
